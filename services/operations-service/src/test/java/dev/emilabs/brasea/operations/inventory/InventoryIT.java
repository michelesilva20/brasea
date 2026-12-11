package dev.emilabs.brasea.operations.inventory;

import static dev.emilabs.brasea.operations.inventory.InventoryTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.inventory.InventoryTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.inventory.InventoryTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.inventory.InventoryTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.inventory.InventoryTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.inventory.InventoryTestSupport.Response;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Estoque real sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app (sem
 * SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class InventoryIT {

  private static final String MIGRATOR_PASSWORD = "migrator-secret";
  private static final String APP_PASSWORD = "app-secret";

  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.7");

  @DynamicPropertySource
  static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", () -> "operations_app");
    registry.add("spring.datasource.password", () -> APP_PASSWORD);
    registry.add("spring.flyway.url", postgres::getJdbcUrl);
    registry.add("spring.flyway.user", () -> "operations_migrator");
    registry.add("spring.flyway.password", () -> MIGRATOR_PASSWORD);
    registry.add("spring.datasource.hikari.maximum-pool-size", () -> "8");
  }

  @BeforeAll
  static void roles() throws Exception {
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create role operations_migrator login password '" + MIGRATOR_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("create role operations_app login password '" + APP_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("grant connect, create on database " + postgres.getDatabaseName() + " to operations_migrator");
      statement.execute("grant connect on database " + postgres.getDatabaseName() + " to operations_app");
    }
  }

  @LocalServerPort
  private int port;

  @Autowired
  private Flyway flyway;

  private final UUID orgA = UUID.randomUUID();
  private final UUID orgB = UUID.randomUUID();
  private final UUID unitA1 = UUID.randomUUID();
  private final UUID unitA2 = UUID.randomUUID();
  private final UUID unitB1 = UUID.randomUUID();
  private final Map<String, String> tokens = new HashMap<>();
  private String owner;
  private String ownerB;
  private String manager;
  private String managerSubject;
  private String cashier;
  private String kitchen;

  @BeforeEach
  void members() {
    String run = UUID.randomUUID().toString().substring(0, 8);
    owner = issue("owner-" + run, orgA, OWNER, Set.of());
    ownerB = issue("owner-b-" + run, orgB, OWNER, Set.of());
    managerSubject = "manager-" + run;
    manager = issue(managerSubject, orgA, MANAGER, Set.of(unitA1));
    cashier = issue("cashier-" + run, orgA, CASHIER, Set.of(unitA1));
    kitchen = issue("kitchen-" + run, orgA, KITCHEN, Set.of(unitA1));
    InventoryTestSupport.bindDecider(tokens, Map.of(orgA, Set.of(unitA1, unitA2), orgB, Set.of(unitB1)));
  }

  private String issue(String subject, UUID organization, InventoryTestSupport.Role role, Set<UUID> units) {
    String token = InventoryTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migração e privilégios

  @Test
  void migrationV4IsAppliedWithForcedRlsAndAnInsertOnlyLedger() throws Exception {
    assertThat(java.util.Arrays.stream(flyway.info().applied()).filter(info -> info.getVersion() != null)
        .map(info -> info.getVersion().getVersion())).containsExactly("1", "2", "3", "4", "5", "6", "7");
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    try (var connection = admin(); var statement = connection.createStatement()) {
      for (String table : List.of("stock_balances", "stock_movements", "inventory_idempotency")) {
        var rls = statement.executeQuery(
            "select relrowsecurity, relforcerowsecurity, pg_get_userbyid(relowner) from pg_class where oid = 'operations." + table + "'::regclass");
        assertThat(rls.next()).isTrue();
        assertThat(rls.getBoolean(1)).as(table + " rls").isTrue();
        assertThat(rls.getBoolean(2)).as(table + " force").isTrue();
        assertThat(rls.getString(3)).as(table + " owner").isEqualTo("operations_migrator");
        for (String privilege : List.of("DELETE", "TRUNCATE")) {
          assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', '" + privilege + "')"))
              .as(table + " " + privilege).isFalse();
        }
      }
      assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations.stock_movements', 'UPDATE')")).isFalse();
      for (String column : List.of("organization_id", "unit_id", "ingredient_id", "reserved", "created_at")) {
        assertThat(bool(statement,
            "select has_column_privilege('operations_app', 'operations.stock_balances', '" + column + "', 'UPDATE')"))
            .as("stock_balances." + column).isFalse();
      }
      assertThat(bool(statement,
          "select has_column_privilege('operations_app', 'operations.stock_balances', 'on_hand', 'UPDATE')")).isTrue();
    }
  }

  @Test
  void v4UpgradesAnExistingV3DatabaseAndKeepsIngredients() throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target("3").load().migrate().migrationsExecuted).isEqualTo(3);
    UUID organization = UUID.randomUUID();
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), null, "ingredients.manage");
      try (var statement = app.createStatement()) {
        statement.executeUpdate("insert into operations.ingredients (id, organization_id, name, name_key, measurement_dimension,"
            + " base_unit, status, created_at, updated_at, version) values (gen_random_uuid(), '" + organization
            + "', 'Antes da V4', 'antes da v4', 'MASS', 'KG', 'ACTIVE', now(), now(), 0)");
      }
      app.commit();
    }
    var upgrade = base.target("4").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(1);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("4");
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), UUID.randomUUID(), "inventory.read");
      assertThat(count(app, "select count(*) from operations.ingredients")).isEqualTo(1);
      assertThat(count(app, "select count(*) from operations.stock_balances")).isZero();
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- ciclo completo pela API

  @Test
  void ownerReceivesAdjustsLosesCountsAndReversesWithAnExactLedger() throws Exception {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    Response receipt = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "2.5", "KG", null), key());
    assertThat(receipt.status()).as(receipt.body()).isEqualTo(201);
    assertThat(receipt.headers().getFirst("Idempotent-Replayed")).isNull();
    assertThat(receipt.headers().getCacheControl()).contains("no-store");
    assertThat(receipt.field("type")).isEqualTo("RECEIPT");
    assertThat(receipt.field("quantity")).isEqualTo("2.5");
    assertThat(receipt.field("unit")).isEqualTo("KG");
    assertThat(receipt.field("delta")).isEqualTo("2500");
    assertThat(receipt.field("balanceAfter")).isEqualTo("2500");
    assertThat(receipt.field("canonicalUnit")).isEqualTo("G");
    assertThat(receipt.field("unitId")).isEqualTo(unitA1.toString());
    assertThat(receipt.field("actorProfileId")).isEqualTo(InventoryTestSupport.profileOf(subjectOf(owner)).toString());

    assertThat(move(owner, orgA, unitA1, movement(flour, "ADJUSTMENT_IN", "250", "G", "Sobra de embalagem"), key()).field("balanceAfter"))
        .isEqualTo("2750");
    assertThat(move(owner, orgA, unitA1, movement(flour, "ADJUSTMENT_OUT", "500000", "MG", "Erro de lançamento"), key()).field("balanceAfter"))
        .isEqualTo("2250");
    Response loss = move(owner, orgA, unitA1, movement(flour, "LOSS", "0.25", "KG", "Umidade"), key());
    assertThat(loss.field("delta")).isEqualTo("-250");
    assertThat(InventoryTestSupport.REQUESTED).contains("inventory.manage", "inventory.count");
    Response count = move(owner, orgA, unitA1, movement(flour, "COUNT", "1.8", "KG", null), key());
    assertThat(count.field("quantity")).isEqualTo("1.8");
    assertThat(count.field("delta")).isEqualTo("-200");
    assertThat(count.field("balanceAfter")).isEqualTo("1800");
    Response same = move(owner, orgA, unitA1, movement(flour, "COUNT", "1800", "G", null), key());
    assertThat(same.status()).isEqualTo(201);
    assertThat(same.field("delta")).isEqualTo("0");

    Response balance = get(owner, orgA, unitA1, "/inventory/balances/" + flour);
    assertThat(balance.status()).isEqualTo(200);
    assertThat(balance.field("onHand")).isEqualTo("1800");
    assertThat(balance.field("reserved")).isEqualTo("0");
    assertThat(balance.field("available")).isEqualTo("1800");
    assertThat(balance.field("onHandInBaseUnit")).isEqualTo("1.8");
    assertThat(balance.field("baseUnit")).isEqualTo("KG");
    assertThat(balance.field("lastMovementAt")).isNotNull();

    // Estorno da contagem com diferença: volta 200 G. Segundo estorno: recusado.
    Response reversal = reverse(owner, orgA, unitA1, count.field("id"), "Contagem feita na prateleira errada", key());
    assertThat(reversal.status()).as(reversal.body()).isEqualTo(201);
    assertThat(reversal.field("type")).isEqualTo("REVERSAL");
    assertThat(reversal.field("delta")).isEqualTo("200");
    assertThat(reversal.field("balanceAfter")).isEqualTo("2000");
    assertThat(reversal.field("reversesMovementId")).isEqualTo(count.field("id"));
    assertThat(reverse(owner, orgA, unitA1, count.field("id"), "De novo", key()).code()).isEqualTo("MOVEMENT_ALREADY_REVERSED");
    assertThat(reverse(owner, orgA, unitA1, reversal.field("id"), "Estorno do estorno", key()).code())
        .isEqualTo("MOVEMENT_NOT_REVERSIBLE");
    assertThat(reverse(owner, orgA, unitA1, same.field("id"), "Sem diferença", key()).code()).isEqualTo("MOVEMENT_NOT_REVERSIBLE");
    // Estornar a entrada de 2500 G com saldo 2000 G deixaria o saldo negativo.
    Response tooMuch = reverse(owner, orgA, unitA1, receipt.field("id"), "Nota cancelada", key());
    assertThat(tooMuch.status()).isEqualTo(409);
    assertThat(tooMuch.code()).isEqualTo("INSUFFICIENT_STOCK");

    Response history = get(owner, orgA, unitA1, "/inventory/movements?ingredientId=" + flour);
    assertThat(history.items()).hasSize(7);
    assertThat(history.items().get(0).get("type")).isEqualTo("REVERSAL");
    Map<String, Object> countRow = history.items().stream().filter(row -> count.field("id").equals(row.get("id"))).findFirst().orElseThrow();
    assertThat(countRow.get("reversedByMovementId")).isEqualTo(reversal.field("id"));
    assertThat(get(owner, orgA, unitA1, "/inventory/movements?type=LOSS").items()).hasSize(1);

    Response summary = get(owner, orgA, unitA1, "/inventory/summary");
    assertThat(summary.json()).containsEntry("activeIngredients", 1).containsEntry("inStock", 1).containsEntry("outOfStock", 0)
        .containsEntry("movementsLast7Days", 7).containsEntry("lossesLast7Days", 1);

    // O livro fecha com o saldo: soma das diferenças = saldo.
    try (var connection = admin(); var statement = connection.createStatement()) {
      var rs = statement.executeQuery("select (select sum(delta) from operations.stock_movements where ingredient_id = '" + flour
          + "' and unit_id = '" + unitA1 + "'), (select on_hand from operations.stock_balances where ingredient_id = '" + flour
          + "' and unit_id = '" + unitA1 + "')");
      rs.next();
      assertThat(rs.getBigDecimal(1)).isEqualByComparingTo(rs.getBigDecimal(2)).isEqualByComparingTo("2000");
    }
  }

  @Test
  void balancesListEveryIngredientOfTheOrganizationWithFiltersAndStableSort() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String milk = ingredient(owner, orgA, "Leite", "VOLUME", "L");
    String eggs = ingredient(owner, orgA, "Ovos", "COUNT", "UNIT");
    move(owner, orgA, unitA1, movement(milk, "RECEIPT", "3", "L", null), key());
    move(owner, orgA, unitA1, movement(eggs, "RECEIPT", "30", "UNIT", null), key());

    Response all = get(owner, orgA, unitA1, "/inventory/balances");
    assertThat(all.status()).isEqualTo(200);
    assertThat(all.items()).extracting(row -> row.get("ingredientName")).containsExactly("Farinha", "Leite", "Ovos");
    assertThat(all.items().get(0).get("onHand")).isEqualTo("0");
    assertThat(all.items().get(0).get("lastMovementAt")).isNull();
    assertThat(all.items().get(1).get("onHand")).isEqualTo("3000");
    assertThat(all.items().get(1).get("onHandInBaseUnit")).isEqualTo("3");
    assertThat(all.items().get(1).get("canonicalUnit")).isEqualTo("ML");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances?stock=OUT_OF_STOCK").items())
        .extracting(row -> row.get("ingredientId")).containsExactly(flour);
    assertThat(get(owner, orgA, unitA1, "/inventory/balances?stock=IN_STOCK&dimension=COUNT").items())
        .extracting(row -> row.get("ingredientId")).containsExactly(eggs);
    assertThat(get(owner, orgA, unitA1, "/inventory/balances?search=lei").items()).hasSize(1);
    assertThat(get(owner, orgA, unitA1, "/inventory/balances?sort=onHand,desc").items())
        .extracting(row -> row.get("ingredientName")).containsExactly("Leite", "Ovos", "Farinha");
    // A outra unidade tem saldo próprio: tudo zero.
    assertThat(get(owner, orgA, unitA2, "/inventory/balances?stock=IN_STOCK").items()).isEmpty();
    for (String invalid : List.of("sort=cost", "stock=LOW", "ingredientStatus=DELETED", "size=0", "dimension=WEIGHT",
        "categoryId=abc")) {
      Response bad = get(owner, orgA, unitA1, "/inventory/balances?" + invalid);
      assertThat(bad.status()).as(invalid).isEqualTo(400);
      assertThat(bad.code()).as(invalid).isEqualTo("INVALID_QUERY");
    }
    Response badPeriod = get(owner, orgA, unitA1, "/inventory/movements?from=2026-12-08T10:00:00Z&to=2026-12-08T09:00:00Z");
    assertThat(badPeriod.code()).isEqualTo("INVALID_QUERY");
  }

  // ---------------------------------------------------------------- papéis

  @Test
  void managerCountsAndRecordsLossesOnlyInTheAssignedUnit() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String received = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "10", "KG", null), key()).field("id");

    InventoryTestSupport.REQUESTED.clear();
    Response loss = move(manager, orgA, unitA1, movement(flour, "LOSS", "1", "KG", "Saco rasgado"), key());
    assertThat(loss.status()).as(loss.body()).isEqualTo(201);
    Response count = move(manager, orgA, unitA1, movement(flour, "COUNT", "8.5", "KG", null), key());
    assertThat(count.status()).isEqualTo(201);
    assertThat(count.field("balanceAfter")).isEqualTo("8500");
    assertThat(InventoryTestSupport.REQUESTED).containsOnly("inventory.count");
    assertThat(get(manager, orgA, unitA1, "/inventory/balances").status()).isEqualTo(200);
    assertThat(get(manager, orgA, unitA1, "/inventory/movements").status()).isEqualTo(200);

    for (String type : List.of("RECEIPT", "ADJUSTMENT_IN", "ADJUSTMENT_OUT")) {
      Response denied = move(manager, orgA, unitA1, movement(flour, type, "1", "KG", "Tentativa"), key());
      assertThat(denied.status()).as(type).isEqualTo(403);
      assertThat(denied.code()).as(type).isEqualTo("ACCESS_DENIED");
    }
    assertThat(reverse(manager, orgA, unitA1, received, "Tentativa", key()).status()).isEqualTo(403);
    Response otherUnit = move(manager, orgA, unitA2, movement(flour, "LOSS", "1", "KG", "Outra unidade"), key());
    assertThat(otherUnit.status()).isEqualTo(403);
    assertThat(otherUnit.code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    assertThat(get(manager, orgA, unitA2, "/inventory/balances").code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + flour).field("onHand")).isEqualTo("8500");

    // Suspensão vale na operação seguinte: não há cache de permissão.
    InventoryTestSupport.suspend(managerSubject);
    assertThat(get(manager, orgA, unitA1, "/inventory/balances").status()).isEqualTo(403);
  }

  @Test
  void cashierAndKitchenHaveNoInventoryAccess() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    for (String token : List.of(cashier, kitchen)) {
      assertThat(get(token, orgA, unitA1, "/inventory/balances").status()).isEqualTo(403);
      assertThat(get(token, orgA, unitA1, "/inventory/summary").status()).isEqualTo(403);
      assertThat(get(token, orgA, unitA1, "/inventory/movements").status()).isEqualTo(403);
      assertThat(move(token, orgA, unitA1, movement(flour, "LOSS", "1", "KG", "Tentativa"), key()).status()).isEqualTo(403);
      assertThat(move(token, orgA, unitA1, movement(flour, "COUNT", "1", "KG", null), key()).status()).isEqualTo(403);
    }
    assertThat(count("select count(*) from operations.stock_movements where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void unitIsRequiredAndCheckedBeforeAnyQuery() {
    InventoryTestSupport.REQUESTED.clear();
    Response missing = call(client(), HttpMethod.GET, "/api/v1/operations/organizations/" + orgA + "/inventory/balances", owner,
        null, Map.of());
    assertThat(missing.status()).isEqualTo(400);
    assertThat(missing.code()).isEqualTo("UNIT_CONTEXT_REQUIRED");
    assertThat(InventoryTestSupport.REQUESTED).isEmpty();
    Response malformed = call(client(), HttpMethod.GET,
        "/api/v1/operations/organizations/" + orgA + "/inventory/balances?unitId=abc", owner, null, Map.of());
    assertThat(malformed.code()).isEqualTo("TENANT_CONTEXT_INVALID");
    Response foreignUnit = get(owner, orgA, unitB1, "/inventory/balances");
    assertThat(foreignUnit.status()).isEqualTo(403);
    assertThat(get(null, orgA, unitA1, "/inventory/balances").status()).isEqualTo(401);
  }

  // ---------------------------------------------------------------- isolamento

  @Test
  void organizationsAndUnitsNeverSeeEachOthersStock() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String received = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "5", "KG", null), key()).field("id");

    // Outra organização: o ingrediente e a movimentação não existem para ela.
    Response foreignIngredient = move(ownerB, orgB, unitB1, movement(flour, "RECEIPT", "1", "KG", null), key());
    assertThat(foreignIngredient.status()).isEqualTo(404);
    assertThat(foreignIngredient.code()).isEqualTo("INGREDIENT_NOT_FOUND");
    assertThat(get(ownerB, orgB, unitB1, "/inventory/balances/" + flour).status()).isEqualTo(404);
    assertThat(reverse(ownerB, orgB, unitB1, received, "Invasão", key()).code()).isEqualTo("STOCK_MOVEMENT_NOT_FOUND");
    assertThat(get(ownerB, orgB, unitB1, "/inventory/movements").items()).isEmpty();
    assertThat(get(owner, orgB, unitB1, "/inventory/balances").status()).isEqualTo(403);

    // Outra unidade da mesma organização: saldo próprio, histórico próprio, sem estorno cruzado.
    assertThat(get(owner, orgA, unitA2, "/inventory/balances/" + flour).field("onHand")).isEqualTo("0");
    assertThat(get(owner, orgA, unitA2, "/inventory/movements").items()).isEmpty();
    assertThat(reverse(owner, orgA, unitA2, received, "Outra unidade", key()).code()).isEqualTo("STOCK_MOVEMENT_NOT_FOUND");
    Response outflow = move(owner, orgA, unitA2, movement(flour, "LOSS", "1", "G", "Sem saldo aqui"), key());
    assertThat(outflow.code()).isEqualTo("INSUFFICIENT_STOCK");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + flour).field("onHand")).isEqualTo("5000");
  }

  @Test
  void rlsBlocksWritesWithoutTheRightContextAndTheLedgerCannotBeRewritten() throws Exception {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String received = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "5", "KG", null), key()).field("id");
    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      // Sem contexto: nada visível.
      assertThat(count(app, "select count(*) from operations.stock_movements")).isZero();
      assertThat(count(app, "select count(*) from operations.stock_balances")).isZero();
      app.rollback();
      // Outra unidade da mesma organização: nada visível.
      bind(app, orgA, UUID.randomUUID(), unitA2, "inventory.read");
      assertThat(count(app, "select count(*) from operations.stock_movements")).isZero();
      app.rollback();
      bind(app, orgA, UUID.randomUUID(), unitA1, "inventory.manage");
      assertThat(count(app, "select count(*) from operations.stock_movements")).isEqualTo(1);
      assertThat(failsWith(app, "update operations.stock_movements set delta = 1 where id = '" + received + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, UUID.randomUUID(), unitA1, "inventory.manage");
      assertThat(failsWith(app, "delete from operations.stock_movements where id = '" + received + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, UUID.randomUUID(), unitA1, "inventory.manage");
      assertThat(failsWith(app, "update operations.stock_balances set on_hand = -1 where ingredient_id = '" + flour + "'"))
          .isEqualTo("23514");
      app.rollback();
      bind(app, orgA, UUID.randomUUID(), unitA1, "inventory.manage");
      assertThat(failsWith(app, "update operations.stock_balances set reserved = 1 where ingredient_id = '" + flour + "'"))
          .isEqualTo("42501");
      app.rollback();
      // inventory.count não grava entrada, nem com SQL direto.
      UUID actor = UUID.randomUUID();
      bind(app, orgA, actor, unitA1, "inventory.count");
      assertThat(failsWith(app, "insert into operations.stock_movements (id, organization_id, unit_id, ingredient_id, movement_type,"
          + " quantity, quantity_unit, delta, balance_after, actor_profile_id, created_at) values (gen_random_uuid(), '" + orgA
          + "', '" + unitA1 + "', '" + flour + "', 'RECEIPT', 1, 'G', 1, 5001, '" + actor + "', now())")).isEqualTo("42501");
      app.rollback();
      // ingredients.manage não grava estoque.
      bind(app, orgA, actor, unitA1, "ingredients.manage");
      assertThat(failsWith(app, "insert into operations.stock_movements (id, organization_id, unit_id, ingredient_id, movement_type,"
          + " quantity, quantity_unit, delta, balance_after, reason, actor_profile_id, created_at) values (gen_random_uuid(), '" + orgA
          + "', '" + unitA1 + "', '" + flour + "', 'LOSS', 1, 'G', -1, 4999, 'x', '" + actor + "', now())")).isEqualTo("42501");
      app.rollback();
    }
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + flour).field("onHand")).isEqualTo("5000");
  }

  // ---------------------------------------------------------------- regras e validação

  @Test
  void archivedIngredientsRefuseInflowsButAcceptOutflowsCountsAndReversals() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String received = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "5", "KG", null), key()).field("id");
    Response archived = call(client(), HttpMethod.POST,
        "/api/v1/operations/organizations/" + orgA + "/ingredients/" + flour + "/archive", owner, null, Map.of("If-Match", "\"0\""));
    assertThat(archived.status()).as(archived.body()).isEqualTo(200);

    for (String type : List.of("RECEIPT", "ADJUSTMENT_IN")) {
      Response refused = move(owner, orgA, unitA1, movement(flour, type, "1", "KG", "Entrada"), key());
      assertThat(refused.status()).as(type).isEqualTo(409);
      assertThat(refused.code()).as(type).isEqualTo("INGREDIENT_ARCHIVED");
    }
    assertThat(move(owner, orgA, unitA1, movement(flour, "ADJUSTMENT_OUT", "1", "KG", "Devolução"), key()).status()).isEqualTo(201);
    assertThat(move(owner, orgA, unitA1, movement(flour, "LOSS", "1", "KG", "Vencido"), key()).status()).isEqualTo(201);
    assertThat(move(owner, orgA, unitA1, movement(flour, "COUNT", "2", "KG", null), key()).status()).isEqualTo(201);
    Response reversal = reverse(owner, orgA, unitA1, received, "Teste de estorno", key());
    assertThat(reversal.code()).isEqualTo("INSUFFICIENT_STOCK");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances?ingredientStatus=ARCHIVED").items()).hasSize(1);
    assertThat(get(owner, orgA, unitA1, "/inventory/balances").items()).isEmpty();
  }

  @Test
  void invalidMovementsAreRefusedWithStableCodesAndChangeNothing() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String eggs = ingredient(owner, orgA, "Ovos", "COUNT", "UNIT");
    Map<String, Object> numeric = new LinkedHashMap<>(movement(flour, "RECEIPT", "1", "KG", null));
    numeric.put("quantity", new BigDecimal("1.5"));
    expect(move(owner, orgA, unitA1, numeric, key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "0.0001", "MG", null), key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "1.1234567", "KG", null), key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "-1", "KG", null), key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "0", "KG", null), key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "1", "L", null), key()), 400, "INCOMPATIBLE_UNIT");
    expect(move(owner, orgA, unitA1, movement(eggs, "RECEIPT", "1.5", "UNIT", null), key()), 400, "INVALID_QUANTITY");
    expect(move(owner, orgA, unitA1, movement(flour, "REVERSAL", "1", "KG", "x"), key()), 400, "INVENTORY_VALIDATION_FAILED");
    expect(move(owner, orgA, unitA1, movement(flour, "CONSUMPTION", "1", "KG", null), key()), 400, "INVENTORY_VALIDATION_FAILED");
    expect(move(owner, orgA, unitA1, movement(flour, "LOSS", "1", "KG", null), key()), 400, "INVENTORY_VALIDATION_FAILED");
    expect(move(owner, orgA, unitA1, movement(flour, "ADJUSTMENT_IN", "1", "KG", " "), key()), 400, "INVENTORY_VALIDATION_FAILED");
    expect(move(owner, orgA, unitA1, movement(flour, "LOSS", "1", "KG", "Quebra"), key()), 409, "INSUFFICIENT_STOCK");
    Map<String, Object> extra = new LinkedHashMap<>(movement(flour, "RECEIPT", "1", "KG", null));
    extra.put("unitCost", "10.00");
    expect(move(owner, orgA, unitA1, extra, key()), 400, "INVENTORY_VALIDATION_FAILED");
    Map<String, Object> retroactive = new LinkedHashMap<>(movement(flour, "RECEIPT", "1", "KG", null));
    retroactive.put("createdAt", "2026-01-01T00:00:00Z");
    expect(move(owner, orgA, unitA1, retroactive, key()), 400, "INVENTORY_VALIDATION_FAILED");
    expect(move(owner, orgA, unitA1, "{\"ingredientId\":", key()), 400, "MALFORMED_REQUEST");
    expect(move(owner, orgA, unitA1, movement(UUID.randomUUID().toString(), "RECEIPT", "1", "KG", null), key()), 404,
        "INGREDIENT_NOT_FOUND");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "1", "KG", null), null), 400, "IDEMPOTENCY_KEY_REQUIRED");
    expect(reverse(owner, orgA, unitA1, UUID.randomUUID().toString(), "Inexistente", key()), 404, "STOCK_MOVEMENT_NOT_FOUND");
    expect(reverse(owner, orgA, unitA1, "abc", "Inexistente", key()), 404, "STOCK_MOVEMENT_NOT_FOUND");
    assertThat(count("select count(*) from operations.stock_movements where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void idempotentRetriesReplayAfterReauthorizationAndNeverDoubleCount() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String key = key();
    Map<String, Object> body = movement(flour, "RECEIPT", "1", "KG", null);
    Response first = move(owner, orgA, unitA1, body, key);
    InventoryTestSupport.REQUESTED.clear();
    Response replay = move(owner, orgA, unitA1, body, key);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(replay.field("id")).isEqualTo(first.field("id"));
    assertThat(InventoryTestSupport.REQUESTED).containsExactly("inventory.manage");
    expect(move(owner, orgA, unitA1, movement(flour, "RECEIPT", "2", "KG", null), key), 409, "IDEMPOTENCY_CONFLICT");
    expect(move(owner, orgA, unitA2, body, key), 409, "IDEMPOTENCY_CONFLICT");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + flour).field("onHand")).isEqualTo("1000");

    String reverseKey = key();
    Response reversed = reverse(owner, orgA, unitA1, first.field("id"), "Nota cancelada", reverseKey);
    Response reversedAgain = reverse(owner, orgA, unitA1, first.field("id"), "Nota cancelada", reverseKey);
    assertThat(reversedAgain.status()).isEqualTo(201);
    assertThat(reversedAgain.field("id")).isEqualTo(reversed.field("id"));
    assertThat(reversedAgain.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + flour).field("onHand")).isEqualTo("0");

    // Identity fora: a repetição também não acontece.
    InventoryTestSupport.identityDown = true;
    assertThat(move(owner, orgA, unitA1, body, key).status()).isEqualTo(503);
  }

  @Test
  void identityOutageFailsClosedAndWritesNothing() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    InventoryTestSupport.identityDown = true;
    Response down = move(owner, orgA, unitA1, movement(flour, "RECEIPT", "1", "KG", null), key());
    assertThat(down.status()).isEqualTo(503);
    assertThat(down.code()).isEqualTo("IDENTITY_UNAVAILABLE");
    assertThat(get(owner, orgA, unitA1, "/inventory/balances").status()).isEqualTo(503);
    InventoryTestSupport.identityDown = false;
    assertThat(count("select count(*) from operations.stock_movements where organization_id = '" + orgA + "'")).isZero();
    assertThat(count("select count(*) from operations.inventory_idempotency where organization_id = '" + orgA + "'")).isZero();
  }

  // ---------------------------------------------------------------- concorrência

  @Test
  void concurrentOutflowsNeverDriveTheBalanceNegative() throws Exception {
    String eggs = ingredient(owner, orgA, "Ovos", "COUNT", "UNIT");
    move(owner, orgA, unitA1, movement(eggs, "RECEIPT", "10", "UNIT", null), key());
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 16; i++) {
      String actor = i % 2 == 0 ? owner : manager;
      calls.add(() -> move(actor, orgA, unitA1, movement(eggs, "LOSS", "1", "UNIT", "Quebra"), key()));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).filteredOn(response -> response.status() == 201).hasSize(10);
    assertThat(responses).filteredOn(response -> response.status() == 409)
        .hasSize(6).allMatch(response -> "INSUFFICIENT_STOCK".equals(response.code()));
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + eggs).field("onHand")).isEqualTo("0");
    assertThat(count("select count(*) from operations.stock_movements where ingredient_id = '" + eggs + "'")).isEqualTo(11);
    assertThat(count("select count(*) from operations.stock_movements where ingredient_id = '" + eggs + "' and balance_after < 0"))
        .isZero();
  }

  @Test
  void concurrentReversalsOfTheSameMovementSucceedOnce() throws Exception {
    String milk = ingredient(owner, orgA, "Leite", "VOLUME", "L");
    String received = move(owner, orgA, unitA1, movement(milk, "RECEIPT", "4", "L", null), key()).field("id");
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 6; i++) {
      calls.add(() -> reverse(owner, orgA, unitA1, received, "Nota duplicada", key()));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).filteredOn(response -> response.status() == 201).hasSize(1);
    assertThat(responses).filteredOn(response -> response.status() == 409)
        .hasSize(5).allMatch(response -> "MOVEMENT_ALREADY_REVERSED".equals(response.code()));
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + milk).field("onHand")).isEqualTo("0");
  }

  @Test
  void concurrentFirstMovementsCreateASingleBalanceRow() throws Exception {
    String salt = ingredient(owner, orgA, "Sal", "MASS", "G");
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 8; i++) {
      calls.add(() -> move(owner, orgA, unitA1, movement(salt, "RECEIPT", "0.5", "G", null), key()));
    }
    assertThat(parallel(calls)).allMatch(response -> response.status() == 201);
    assertThat(count("select count(*) from operations.stock_balances where ingredient_id = '" + salt + "'")).isEqualTo(1);
    assertThat(get(owner, orgA, unitA1, "/inventory/balances/" + salt).field("onHand")).isEqualTo("4");
  }

  // ---------------------------------------------------------------- utilidades

  private static void expect(Response response, int status, String code) {
    assertThat(response.status()).as(response.body()).isEqualTo(status);
    assertThat(response.code()).as(response.body()).isEqualTo(code);
  }

  private String subjectOf(String token) {
    return tokens.entrySet().stream().filter(entry -> entry.getValue().equals(token)).map(Map.Entry::getKey).findFirst().orElseThrow();
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  private static String key() {
    return "key-" + UUID.randomUUID().toString().replace("-", "");
  }

  private static Map<String, Object> movement(String ingredientId, String type, String quantity, String unit, String reason) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("ingredientId", ingredientId);
    body.put("type", type);
    body.put("quantity", quantity);
    body.put("unit", unit);
    if (reason != null) {
      body.put("reason", reason);
    }
    return body;
  }

  private String ingredient(String token, UUID organization, String name, String dimension, String baseUnit) {
    Response created = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/ingredients", token,
        Map.of("name", name, "measurementDimension", dimension, "baseUnit", baseUnit), Map.of("Idempotency-Key", key()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    return created.field("id");
  }

  private Response move(String token, UUID organization, UUID unit, Object body, String key) {
    Map<String, String> headers = key == null ? Map.of() : Map.of("Idempotency-Key", key);
    return call(client(), HttpMethod.POST,
        "/api/v1/operations/organizations/" + organization + "/inventory/movements?unitId=" + unit, token, body, headers);
  }

  private Response reverse(String token, UUID organization, UUID unit, String movementId, String reason, String key) {
    return call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/inventory/movements/"
        + movementId + "/reverse?unitId=" + unit, token, Map.of("reason", reason), Map.of("Idempotency-Key", key));
  }

  private Response get(String token, UUID organization, UUID unit, String path) {
    String separator = path.contains("?") ? "&" : "?";
    return call(client(), HttpMethod.GET,
        "/api/v1/operations/organizations/" + organization + path + separator + "unitId=" + unit, token, null, Map.of());
  }

  private static List<Response> parallel(List<Callable<Response>> calls) throws Exception {
    ExecutorService executor = Executors.newFixedThreadPool(calls.size());
    CountDownLatch start = new CountDownLatch(1);
    List<Future<Response>> futures = new ArrayList<>();
    for (Callable<Response> call : calls) {
      futures.add(executor.submit(() -> {
        start.await();
        return call.call();
      }));
    }
    start.countDown();
    List<Response> responses = new ArrayList<>();
    for (Future<Response> future : futures) {
      responses.add(future.get(60, TimeUnit.SECONDS));
    }
    executor.shutdownNow();
    return responses;
  }

  private static boolean bool(java.sql.Statement statement, String sql) throws SQLException {
    var rs = statement.executeQuery(sql);
    rs.next();
    return rs.getBoolean(1);
  }

  private static long count(String sql) {
    try (var connection = admin()) {
      return count(connection, sql);
    } catch (SQLException exception) {
      throw new IllegalStateException(exception);
    }
  }

  private static Connection admin() throws SQLException {
    return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
  }

  private static Connection runtime() throws SQLException {
    return DriverManager.getConnection(postgres.getJdbcUrl(), "operations_app", APP_PASSWORD);
  }

  private static void bind(Connection connection, UUID organization, UUID profile, UUID unit, String permission)
      throws SQLException {
    try (var statement = connection.prepareStatement(
        "select set_config('brasea.organization_id', ?, true), set_config('brasea.profile_id', ?, true),"
            + " set_config('brasea.unit_id', ?, true), set_config('brasea.permission', ?, true)")) {
      statement.setString(1, organization.toString());
      statement.setString(2, profile.toString());
      statement.setString(3, unit == null ? "" : unit.toString());
      statement.setString(4, permission);
      statement.execute();
    }
  }

  private static long count(Connection connection, String sql) throws SQLException {
    try (var statement = connection.createStatement(); var result = statement.executeQuery(sql)) {
      result.next();
      return result.getLong(1);
    }
  }

  private static String failsWith(Connection connection, String sql) {
    try (var statement = connection.createStatement()) {
      statement.execute(sql);
      return "OK";
    } catch (SQLException exception) {
      return exception.getSQLState();
    }
  }
}
