package dev.emilabs.brasea.operations.costing;

import static dev.emilabs.brasea.operations.costing.CostingTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.costing.CostingTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.costing.CostingTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.costing.CostingTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.costing.CostingTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.costing.CostingTestSupport.Response;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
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
 * Custos reais sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app
 * (sem SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class CostingIT {

  private static final String MIGRATOR_PASSWORD = "migrator-secret";
  private static final String APP_PASSWORD = "app-secret";
  private static final List<String> TABLES = List.of("ingredient_costs", "costing_idempotency");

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
  private String kitchen;
  private String cashier;

  @BeforeEach
  void members() {
    String run = UUID.randomUUID().toString().substring(0, 8);
    owner = issue("owner-" + run, orgA, OWNER, Set.of());
    ownerB = issue("owner-b-" + run, orgB, OWNER, Set.of());
    manager = issue("manager-" + run, orgA, MANAGER, Set.of(unitA1));
    kitchen = issue("kitchen-" + run, orgA, KITCHEN, Set.of(unitA1));
    cashier = issue("cashier-" + run, orgA, CASHIER, Set.of(unitA1));
    CostingTestSupport.bindDecider(tokens, Map.of(orgA, Set.of(unitA1, unitA2), orgB, Set.of(unitB1)));
  }

  private String issue(String subject, UUID organization, CostingTestSupport.Role role, Set<UUID> units) {
    String token = CostingTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migração e privilégios

  @Test
  void migrationV6IsAppliedWithForcedRlsAndAnInsertOnlyLedger() throws Exception {
    assertThat(java.util.Arrays.stream(flyway.info().applied()).filter(info -> info.getVersion() != null)
        .map(info -> info.getVersion().getVersion())).containsExactly("1", "2", "3", "4", "5", "6", "7");
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    try (var connection = admin(); var statement = connection.createStatement()) {
      for (String table : TABLES) {
        var rls = statement.executeQuery(
            "select relrowsecurity, relforcerowsecurity, pg_get_userbyid(relowner) from pg_class where oid = 'operations." + table + "'::regclass");
        assertThat(rls.next()).isTrue();
        assertThat(rls.getBoolean(1)).as(table + " rls").isTrue();
        assertThat(rls.getBoolean(2)).as(table + " force").isTrue();
        assertThat(rls.getString(3)).as(table + " owner").isEqualTo("operations_migrator");
        for (String privilege : List.of("UPDATE", "DELETE", "TRUNCATE")) {
          assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', '" + privilege + "')"))
              .as(table + " " + privilege).isFalse();
        }
      }
      assertThat(bool(statement, "select has_any_column_privilege('operations_app', 'operations.ingredient_costs', 'UPDATE')"))
          .isFalse();
    }
  }

  @Test
  void v6UpgradesAnExistingV5DatabaseAndKeepsRecipesAndIngredients() throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target("5").load().migrate().migrationsExecuted).isEqualTo(5);
    UUID organization = UUID.randomUUID();
    UUID actor = UUID.randomUUID();
    UUID flour = UUID.randomUUID();
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, actor, null, "ingredients.manage");
      try (var statement = app.createStatement()) {
        statement.executeUpdate("insert into operations.ingredients (id, organization_id, name, name_key, measurement_dimension,"
            + " base_unit, status, created_at, updated_at, version) values ('" + flour + "', '" + organization
            + "', 'Antes da V6', 'antes da v6', 'MASS', 'KG', 'ACTIVE', now(), now(), 0)");
      }
      app.commit();
    }
    var upgrade = base.target("6").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(1);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("6");
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, actor, null, "costs.manage");
      assertThat(count(app, "select count(*) from operations.ingredients")).isEqualTo(1);
      assertThat(failsWith(app, insertCost(organization, flour, actor, 1, "1.50", "1", "KG", "1000"))).isEqualTo("OK");
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- custo do ingrediente

  @Test
  void ownerRecordsCostsAndTheLatestEntryIsCurrent() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String water = ingredient(owner, orgA, "Água", "VOLUME", "L");
    assertThat(get(owner, orgA, null, "/ingredient-costs/" + flour + "/entries").items()).isEmpty();

    String key = key();
    Response first = cost(owner, orgA, flour, "28.9", "5", "KG", key);
    assertThat(first.status()).as(first.body()).isEqualTo(201);
    assertThat(first.headers().getCacheControl()).contains("no-store");
    assertThat(first.json()).containsEntry("ingredientId", flour).containsEntry("number", 1).containsEntry("amount", "28.90")
        .containsEntry("currency", "BRL").containsEntry("quantity", "5").containsEntry("unit", "KG")
        .containsEntry("recordedByProfileId", CostingTestSupport.profileOf(subjectOf(owner)).toString());

    // Mesma chave e conteúdo equivalente repetem a resposta; conteúdo diferente é conflito.
    Response replay = cost(owner, orgA, flour, "28.90", "5.0", "KG", key);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(replay.json()).isEqualTo(first.json());
    expect(cost(owner, orgA, flour, "30.00", "5", "KG", key), 409, "IDEMPOTENCY_CONFLICT");
    expect(cost(owner, orgA, flour, "30.00", "5", "KG", "curta"), 400, "IDEMPOTENCY_KEY_REQUIRED");

    assertThat(cost(owner, orgA, flour, "10.00", "3000", "G", key()).field("number")).isEqualTo("2");
    assertThat(cost(owner, orgA, water, "0", "1", "L", key()).field("amount")).isEqualTo("0.00");

    Response history = get(owner, orgA, null, "/ingredient-costs/" + flour + "/entries");
    assertThat(history.items()).extracting(entry -> entry.get("number")).containsExactly(2, 1);
    assertThat(history.items()).extracting(entry -> entry.get("amount")).containsExactly("10.00", "28.90");
    assertThat(get(owner, orgA, null, "/ingredient-costs/" + flour + "/entries?size=1&page=1").items())
        .extracting(entry -> entry.get("number")).containsExactly(1);

    Map<String, Object> line = get(owner, orgA, null, "/ingredient-costs?search=farin").items().getFirst();
    assertThat(line).containsEntry("ingredientName", "Farinha").containsEntry("baseUnit", "KG")
        .containsEntry("costPerBaseUnit", "3.3333");
    assertThat(map(line.get("currentCost"))).containsEntry("number", 2).containsEntry("quantity", "3000");
    assertThat(count("select count(*) from operations.ingredient_costs where organization_id = '" + orgA + "'")).isEqualTo(3);
  }

  @Test
  void invalidCostsAreRefusedWithoutWriting() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    expect(cost(owner, orgA, flour, "-1", "1", "KG", key()), 400, "INVALID_AMOUNT");
    expect(cost(owner, orgA, flour, "1.999", "1", "KG", key()), 400, "INVALID_AMOUNT");
    expect(cost(owner, orgA, flour, "1", "0", "KG", key()), 400, "INVALID_QUANTITY");
    expect(cost(owner, orgA, flour, "1", "1", "ML", key()), 400, "INCOMPATIBLE_UNIT");
    expect(record(owner, orgA, null, flour, Map.of("amount", 1.5, "currency", "BRL", "quantity", "1", "unit", "KG"), key()),
        400, "INVALID_AMOUNT");
    expect(record(owner, orgA, null, flour, Map.of("amount", "1", "currency", "USD", "quantity", "1", "unit", "KG"), key()),
        400, "COST_VALIDATION_FAILED");
    expect(record(owner, orgA, null, flour, Map.of("amount", "1", "currency", "BRL", "quantity", "1", "unit", "KG",
        "organizationId", orgB.toString()), key()), 400, "COST_VALIDATION_FAILED");
    expect(cost(owner, orgA, UUID.randomUUID().toString(), "1", "1", "KG", key()), 404, "INGREDIENT_NOT_FOUND");
    expect(cost(owner, orgA, "nao-e-uuid", "1", "1", "KG", key()), 404, "INGREDIENT_NOT_FOUND");
    expect(get(owner, orgA, null, "/ingredient-costs/" + UUID.randomUUID() + "/entries"), 404, "INGREDIENT_NOT_FOUND");
    assertThat(count("select count(*) from operations.ingredient_costs where organization_id = '" + orgA + "'")).isZero();
    assertThat(count("select count(*) from operations.costing_idempotency where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void archivedIngredientKeepsItsLastCostButTakesNoNewOne() {
    String lard = ingredient(owner, orgA, "Banha", "MASS", "KG");
    String key = key();
    assertThat(cost(owner, orgA, lard, "20", "1", "KG", key).status()).isEqualTo(201);
    String recipe = published("Torresmo", null, yieldOf("2", "PORTION"), List.of(item(lard, "500", "G")));
    Response archived = post(owner, orgA, "/ingredients/" + lard + "/archive", "0");
    assertThat(archived.status()).as(archived.body()).isEqualTo(200);

    expect(cost(owner, orgA, lard, "25", "1", "KG", key()), 409, "INGREDIENT_ARCHIVED");
    assertThat(cost(owner, orgA, lard, "20", "1", "KG", key).headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(get(owner, orgA, null, "/ingredient-costs").items()).isEmpty();
    assertThat(get(owner, orgA, null, "/ingredient-costs?status=ARCHIVED").items()).hasSize(1);
    Response sheet = get(owner, orgA, null, "/recipe-costs/" + recipe);
    assertThat(sheet.json()).containsEntry("coverage", "COMPLETE").containsEntry("total", "10.00");
    assertThat(sheet.items().getFirst()).containsEntry("ingredientStatus", "ARCHIVED");
  }

  // ---------------------------------------------------------------- custo da ficha

  @Test
  void recipeCostFollowsCurrentCostsAndComparesWithThePrice() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String egg = ingredient(owner, orgA, "Ovo", "COUNT", "UNIT");
    String product = product(owner, orgA, "Bolo", "BOLO-1", "12.00");
    String recipe = published("Bolo", product, yieldOf("4", "PORTION"), List.of(item(flour, "1", "KG"), item(egg, "6", "UNIT")));

    cost(owner, orgA, flour, "10.00", "3", "KG", key());
    Response incomplete = get(owner, orgA, null, "/recipe-costs/" + recipe);
    assertThat(incomplete.json()).containsEntry("coverage", "INCOMPLETE").containsEntry("missingItems", 1)
        .containsEntry("total", null).containsEntry("costPerYieldUnit", null).containsEntry("priceComparison", null)
        .doesNotContainKey("knownSubtotal");
    assertThat(incomplete.items().get(1)).containsEntry("ingredientName", "Ovo").containsEntry("reference", null)
        .containsEntry("cost", null);

    cost(owner, orgA, egg, "20.00", "30", "UNIT", key());
    Response complete = get(owner, orgA, null, "/recipe-costs/" + recipe);
    // 10/3 + 4 = 7,3333…; por porção 1,83; 15,28% de R$ 12,00.
    assertThat(complete.json()).containsEntry("coverage", "COMPLETE").containsEntry("missingItems", 0)
        .containsEntry("versionNumber", 1).containsEntry("productName", "Bolo").containsEntry("currency", "BRL")
        .containsEntry("total", "7.33").containsEntry("costPerYieldUnit", "1.83");
    assertThat(map(complete.json().get("yield"))).containsEntry("quantity", "4").containsEntry("unit", "PORTION");
    assertThat(map(complete.json().get("priceComparison"))).containsEntry("price", "12.00")
        .containsEntry("costPercent", "15.28").containsEntry("grossMargin", "10.17");
    assertThat(complete.items()).extracting(line -> line.get("cost")).containsExactly("3.3333", "4.0000");
    assertThat(map(complete.items().getFirst().get("reference"))).containsEntry("amount", "10.00").containsEntry("number", 1);

    // Custo novo muda a ficha na hora, sem publicar versão.
    cost(owner, orgA, flour, "6.00", "1", "KG", key());
    assertThat(get(owner, orgA, null, "/recipe-costs/" + recipe).json()).containsEntry("total", "10.00");
  }

  @Test
  void menuItemCostComparesWithTheEffectivePriceOfTheUnit() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String egg = ingredient(owner, orgA, "Ovo", "COUNT", "UNIT");
    String cake = product(owner, orgA, "Bolo", "BOLO-M", "12.00");
    String water = product(owner, orgA, "Água", "AGUA-M", "5.00");
    published("Bolo do cardápio", cake, yieldOf("4", "PORTION"), List.of(item(flour, "1", "KG"), item(egg, "6", "UNIT")));
    cost(owner, orgA, flour, "10.00", "3", "KG", key());
    cost(owner, orgA, egg, "20.00", "30", "UNIT", key());

    Response added = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + orgA + "/units/" + unitA1
        + "/menu/items", owner, Map.of("productIds", List.of(cake, water)), Map.of("Idempotency-Key", key()));
    assertThat(added.status()).as(added.body()).isEqualTo(201);
    String cakeItem = added.items().stream().filter(line -> cake.equals(line.get("productId"))).findFirst()
        .orElseThrow().get("id").toString();

    Response catalogPrice = get(owner, orgA, unitA1, "/menu-item-costs");
    assertThat(catalogPrice.status()).as(catalogPrice.body()).isEqualTo(200);
    Map<String, Object> cakeCost = catalogPrice.items().stream().filter(line -> cake.equals(line.get("productId")))
        .findFirst().orElseThrow();
    assertThat(cakeCost).containsEntry("status", "COMPLETE").containsEntry("costPerPortion", "1.83")
        .containsEntry("menuItemId", cakeItem);
    assertThat(map(cakeCost.get("priceComparison"))).containsEntry("price", "12.00").containsEntry("costPercent", "15.28");
    assertThat(catalogPrice.items().stream().filter(line -> water.equals(line.get("productId"))).findFirst().orElseThrow())
        .containsEntry("status", "NO_RECIPE").containsEntry("costPerPortion", null).containsEntry("priceComparison", null);

    Response priced = call(client(), HttpMethod.PATCH, "/api/v1/operations/organizations/" + orgA + "/units/" + unitA1
        + "/menu/items/" + cakeItem, owner, Map.of("unitPrice", Map.of("amount", "15.00", "currency", "BRL")),
        Map.of("If-Match", "\"0\""));
    assertThat(priced.status()).as(priced.body()).isEqualTo(200);
    Map<String, Object> unitPrice = get(manager, orgA, unitA1, "/menu-item-costs").items().stream()
        .filter(line -> cake.equals(line.get("productId"))).findFirst().orElseThrow();
    // 1,8333… sobre R$ 15,00 = 12,22%; margem 13,17.
    assertThat(map(unitPrice.get("priceComparison"))).containsEntry("price", "15.00").containsEntry("costPercent", "12.22")
        .containsEntry("grossMargin", "13.17");
    // A outra unidade não tem cardápio: lista vazia.
    assertThat(get(owner, orgA, unitA2, "/menu-item-costs").items()).isEmpty();

    expect(get(owner, orgA, null, "/menu-item-costs"), 400, "UNIT_CONTEXT_REQUIRED");
    expect(get(manager, orgA, unitA2, "/menu-item-costs"), 403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(get(kitchen, orgA, unitA1, "/menu-item-costs"), 403, "ACCESS_DENIED");
  }

  @Test
  void draftAndPublishedContentsAreCostedSeparately() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    cost(owner, orgA, flour, "5.00", "1", "KG", key());
    String recipe = create(owner, orgA, recipeBody("Pão", null, null), key()).field("id");
    expect(get(owner, orgA, null, "/recipe-costs/" + recipe), 404, "RECIPE_VERSION_NOT_FOUND");
    assertThat(get(owner, orgA, null, "/recipe-costs/" + recipe + "?content=DRAFT").json())
        .containsEntry("coverage", "EMPTY").containsEntry("total", null).containsEntry("yield", null)
        .containsEntry("versionNumber", null);

    draft(owner, orgA, recipe, "0", content(yieldOf("2", "KG"), List.of(item(flour, "1", "KG")), List.of("Asse"), null));
    assertThat(publish(owner, orgA, recipe, "1", key()).status()).isEqualTo(201);
    draft(owner, orgA, recipe, "2", content(null, List.of(item(flour, "2", "KG")), List.of("Asse"), null));

    assertThat(get(owner, orgA, null, "/recipe-costs/" + recipe).json()).containsEntry("total", "5.00")
        .containsEntry("costPerYieldUnit", "2.5000").containsEntry("priceComparison", null);
    assertThat(get(owner, orgA, null, "/recipe-costs/" + recipe + "?content=DRAFT").json()).containsEntry("total", "10.00")
        .containsEntry("costPerYieldUnit", null);
    expect(get(owner, orgA, null, "/recipe-costs/" + recipe + "?content=OLD"), 400, "INVALID_QUERY");
    expect(get(owner, orgA, null, "/recipe-costs/" + UUID.randomUUID()), 404, "RECIPE_NOT_FOUND");
    expect(get(owner, orgA, null, "/recipe-costs/abc"), 404, "RECIPE_NOT_FOUND");
  }

  @Test
  void listsFiltersAndSummaryCountRealRows() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String salt = ingredient(owner, orgA, "Sal", "MASS", "G");
    cost(owner, orgA, flour, "5.00", "1", "KG", key());
    String bread = published("Pão", null, yieldOf("10", "UNIT"), List.of(item(flour, "1", "KG")));
    String salted = published("Pão salgado", null, yieldOf("10", "UNIT"), List.of(item(flour, "1", "KG"), item(salt, "10", "G")));
    create(owner, orgA, recipeBody("Só rascunho", null, null), key());

    assertThat(get(owner, orgA, null, "/ingredient-costs/summary").json()).containsEntry("activeIngredients", 2)
        .containsEntry("withCost", 1).containsEntry("withoutCost", 1).containsEntry("publishedRecipes", 2)
        .containsEntry("completeRecipes", 1).containsEntry("incompleteRecipes", 1);
    assertThat(get(owner, orgA, null, "/ingredient-costs?cost=WITH").items()).extracting(line -> line.get("ingredientId"))
        .containsExactly(flour);
    Response without = get(owner, orgA, null, "/ingredient-costs?cost=WITHOUT");
    assertThat(without.items()).extracting(line -> line.get("ingredientId")).containsExactly(salt);
    assertThat(without.items().getFirst()).containsEntry("currentCost", null).containsEntry("costPerBaseUnit", null);
    assertThat(get(owner, orgA, null, "/ingredient-costs?sort=recordedAt,desc").items())
        .extracting(line -> line.get("ingredientId")).containsExactly(flour, salt);
    assertThat(get(owner, orgA, null, "/ingredient-costs?sort=name,desc").items())
        .extracting(line -> line.get("ingredientId")).containsExactly(salt, flour);

    assertThat(get(owner, orgA, null, "/recipe-costs").items()).extracting(line -> line.get("recipeId"))
        .containsExactly(bread, salted);
    assertThat(get(owner, orgA, null, "/recipe-costs?coverage=COMPLETE").items()).extracting(line -> line.get("recipeId"))
        .containsExactly(bread);
    assertThat(get(owner, orgA, null, "/recipe-costs?coverage=INCOMPLETE").items()).extracting(line -> line.get("recipeId"))
        .containsExactly(salted);
    assertThat(get(owner, orgA, null, "/recipe-costs?search=salg").items()).hasSize(1);
    assertThat(get(owner, orgA, null, "/recipe-costs?search=%25").items()).isEmpty();
    assertThat(get(owner, orgA, null, "/recipe-costs?size=1&page=1").json()).containsEntry("totalElements", 2)
        .containsEntry("totalPages", 2);
    for (String invalid : List.of("/recipe-costs?sort=total", "/recipe-costs?coverage=EMPTY", "/recipe-costs?size=0",
        "/ingredient-costs?cost=MAYBE", "/ingredient-costs?status=OLD", "/ingredient-costs?sort=amount")) {
      expect(get(owner, orgA, null, invalid), 400, "INVALID_QUERY");
    }
  }

  // ---------------------------------------------------------------- papéis, isolamento e RLS

  @Test
  void onlyOwnerRecordsManagerReadsKitchenAndCashierSeeNothing() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    cost(owner, orgA, flour, "5.00", "1", "KG", key());
    String recipe = published("Pão", null, yieldOf("1", "UNIT"), List.of(item(flour, "1", "KG")));

    assertThat(get(manager, orgA, unitA1, "/ingredient-costs").items()).hasSize(1);
    assertThat(get(manager, orgA, unitA1, "/recipe-costs/" + recipe).json()).containsEntry("total", "5.00");
    expect(get(manager, orgA, unitA2, "/ingredient-costs"), 403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(record(manager, orgA, unitA1, flour, costBody("6", "1", "KG"), key()), 403, "ACCESS_DENIED");
    for (String token : List.of(kitchen, cashier)) {
      for (String path : List.of("/ingredient-costs", "/ingredient-costs/summary", "/ingredient-costs/" + flour + "/entries",
          "/recipe-costs", "/recipe-costs/" + recipe)) {
        expect(get(token, orgA, unitA1, path), 403, "ACCESS_DENIED");
      }
      expect(record(token, orgA, unitA1, flour, costBody("6", "1", "KG"), key()), 403, "ACCESS_DENIED");
    }
    // A cozinha continua lendo a receita, sem nenhum valor.
    Response recipeRead = get(kitchen, orgA, unitA1, "/recipes/" + recipe);
    assertThat(recipeRead.status()).isEqualTo(200);
    assertThat(recipeRead.body()).doesNotContain("amount", "cost", "total");
    assertThat(call(client(), HttpMethod.GET, "/api/v1/operations/organizations/" + orgA + "/ingredient-costs", null, null,
        Map.of()).status()).isEqualTo(401);
    assertThat(CostingTestSupport.REQUESTED).contains("costs.read", "costs.manage");
  }

  @Test
  void organizationsAreIsolated() {
    String flourB = ingredient(ownerB, orgB, "Farinha B", "MASS", "KG");
    cost(ownerB, orgB, flourB, "5.00", "1", "KG", key());

    expect(get(owner, orgB, null, "/ingredient-costs"), 403, "ACCESS_DENIED");
    expect(get(owner, orgA, null, "/ingredient-costs/" + flourB + "/entries"), 404, "INGREDIENT_NOT_FOUND");
    expect(cost(owner, orgA, flourB, "1", "1", "KG", key()), 404, "INGREDIENT_NOT_FOUND");
    assertThat(get(owner, orgA, null, "/ingredient-costs").items()).isEmpty();
    assertThat(get(owner, orgA, null, "/ingredient-costs/summary").json()).containsEntry("withCost", 0);
  }

  @Test
  void identityOutageFailsClosedWithoutWriting() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    CostingTestSupport.identityDown = true;
    expect(cost(owner, orgA, flour, "5", "1", "KG", key()), 503, "IDENTITY_UNAVAILABLE");
    expect(get(owner, orgA, null, "/recipe-costs"), 503, "IDENTITY_UNAVAILABLE");
    CostingTestSupport.identityDown = false;
    assertThat(count("select count(*) from operations.ingredient_costs where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void rlsHidesCostsFromOtherPermissionsAndTheLedgerCannotBeRewritten() throws Exception {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    cost(owner, orgA, flour, "5.00", "1", "KG", key());
    UUID ingredient = UUID.fromString(flour);
    UUID actor = UUID.randomUUID();
    String all = "select count(*) from operations.ingredient_costs";
    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      assertThat(count(app, all)).isZero();
      app.rollback();
      for (String permission : List.of("recipes.read", "recipes.manage", "ingredients.manage", "inventory.read")) {
        bind(app, orgA, actor, null, permission);
        assertThat(count(app, all)).as(permission).isZero();
        app.rollback();
      }
      bind(app, orgB, actor, null, "costs.manage");
      assertThat(count(app, all)).isZero();
      app.rollback();
      bind(app, orgA, actor, null, "costs.read");
      assertThat(count(app, all)).isEqualTo(1);
      assertThat(failsWith(app, insertCost(orgA, ingredient, actor, 2, "1", "1", "KG", "1000"))).isEqualTo("42501");
      app.rollback();
      // Nem em nome de outra pessoa, nem reescrevendo, nem apagando.
      assertManageFails(app, actor, insertCost(orgA, ingredient, UUID.randomUUID(), 2, "1", "1", "KG", "1000"), "42501");
      assertManageFails(app, actor, "update operations.ingredient_costs set amount = 0", "42501");
      assertManageFails(app, actor, "delete from operations.ingredient_costs", "42501");
      // O banco repete unidade, conversão, sinal e numeração.
      assertManageFails(app, actor, insertCost(orgA, ingredient, actor, 2, "1", "1", "ML", "1"), "P0001");
      assertManageFails(app, actor, insertCost(orgA, ingredient, actor, 2, "1", "1", "KG", "1"), "23514");
      assertManageFails(app, actor, insertCost(orgA, ingredient, actor, 2, "-1", "1", "KG", "1000"), "23514");
      assertManageFails(app, actor, insertCost(orgA, ingredient, actor, 1, "1", "1", "KG", "1000"), "23505");
    }
    assertThat(count("select count(*) from operations.ingredient_costs where ingredient_id = '" + flour + "'")).isEqualTo(1);
  }

  private void assertManageFails(Connection app, UUID actor, String sql, String state) throws SQLException {
    bind(app, orgA, actor, null, "costs.manage");
    assertThat(failsWith(app, sql)).as(sql).isEqualTo(state);
    app.rollback();
  }

  private static String insertCost(UUID organization, UUID ingredient, UUID actor, int number, String amount,
      String quantity, String unit, String canonical) {
    return "insert into operations.ingredient_costs (organization_id, ingredient_id, number, amount, currency, quantity,"
        + " quantity_unit, canonical_quantity, recorded_at, recorded_by) values ('" + organization + "', '" + ingredient
        + "', " + number + ", " + amount + ", 'BRL', " + quantity + ", '" + unit + "', " + canonical + ", now(), '" + actor + "')";
  }

  private static Map<String, Object> costBody(String amount, String quantity, String unit) {
    return Map.of("amount", amount, "currency", "BRL", "quantity", quantity, "unit", unit);
  }

  private Response cost(String token, UUID organization, String ingredient, String amount, String quantity, String unit,
      String key) {
    return record(token, organization, null, ingredient, costBody(amount, quantity, unit), key);
  }

  private Response record(String token, UUID organization, UUID unit, String ingredient, Map<String, Object> body, String key) {
    return call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/ingredient-costs/"
        + ingredient + "/entries" + (unit == null ? "" : "?unitId=" + unit), token, body, Map.of("Idempotency-Key", key));
  }

  private String published(String name, String product, Map<String, Object> yield, List<Map<String, Object>> items) {
    String recipe = create(owner, orgA, recipeBody(name, null, product), key()).field("id");
    draft(owner, orgA, recipe, "0", content(yield, items, List.of("Prepare"), null));
    Response version = publish(owner, orgA, recipe, "1", key());
    assertThat(version.status()).as(version.body()).isEqualTo(201);
    return recipe;
  }

  // ---------------------------------------------------------------- utilidades

  private static void expect(Response response, int status, String code) {
    assertThat(response.status()).as(response.body()).isEqualTo(status);
    assertThat(response.code()).as(response.body()).isEqualTo(code);
  }

  private String subjectOf(String token) {
    return tokens.entrySet().stream().filter(entry -> entry.getValue().equals(token)).findFirst().orElseThrow().getKey();
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private static String key() {
    return UUID.randomUUID().toString().replace("-", "");
  }

  private static String recipes(UUID organization) {
    return "/api/v1/operations/organizations/" + organization + "/recipes";
  }

  private static Map<String, Object> recipeBody(String name, String description, String productId) {
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    if (description != null) {
      body.put("description", description);
    }
    if (productId != null) {
      body.put("productId", productId);
    }
    return body;
  }

  private static Map<String, Object> yieldOf(String quantity, String unit) {
    return Map.of("quantity", quantity, "unit", unit);
  }

  private static Map<String, Object> item(String ingredientId, String quantity, String unit) {
    return Map.of("ingredientId", ingredientId, "quantity", quantity, "unit", unit);
  }

  private static Map<String, Object> content(
      Map<String, Object> yield, List<Map<String, Object>> items, List<String> steps, String notes) {
    Map<String, Object> body = new HashMap<>();
    body.put("yield", yield);
    body.put("items", items);
    body.put("steps", steps);
    body.put("notes", notes);
    return body;
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> list(Object value) {
    return (List<Map<String, Object>>) value;
  }

  private String ingredient(String token, UUID organization, String name, String dimension, String baseUnit) {
    Response created = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/ingredients", token,
        Map.of("name", name, "measurementDimension", dimension, "baseUnit", baseUnit), Map.of("Idempotency-Key", key()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    return created.field("id");
  }

  private String product(String token, UUID organization, String name, String sku, String price) {
    Response category = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/categories",
        token, Map.of("name", "Categoria " + sku), Map.of("Idempotency-Key", key()));
    assertThat(category.status()).as(category.body()).isEqualTo(201);
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    body.put("sku", sku);
    body.put("categoryId", category.field("id"));
    body.put("basePrice", Map.of("amount", price, "currency", "BRL"));
    Response created = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/products",
        token, body, Map.of("Idempotency-Key", key()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    return created.field("id");
  }

  private Response create(String token, UUID organization, Map<String, Object> body, String key) {
    return call(client(), HttpMethod.POST, recipes(organization), token, body, Map.of("Idempotency-Key", key));
  }

  private Response draft(String token, UUID organization, String recipe, String version, Map<String, Object> body) {
    return call(client(), HttpMethod.PUT, recipes(organization) + "/" + recipe + "/draft", token, body,
        Map.of("If-Match", "\"" + version + "\""));
  }

  private Response publish(String token, UUID organization, String recipe, String version, String key) {
    Map<String, String> headers = new HashMap<>();
    headers.put("Idempotency-Key", key);
    if (version != null) {
      headers.put("If-Match", "\"" + version + "\"");
    }
    return call(client(), HttpMethod.POST, recipes(organization) + "/" + recipe + "/versions", token, null, headers);
  }

  private Response post(String token, UUID organization, String path, String version) {
    return call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + path, token, null,
        Map.of("If-Match", "\"" + version + "\""));
  }

  private Response get(String token, UUID organization, UUID unit, String path) {
    String suffix = unit == null ? "" : (path.contains("?") ? "&" : "?") + "unitId=" + unit;
    return call(client(), HttpMethod.GET, "/api/v1/operations/organizations/" + organization + path + suffix, token, null,
        Map.of());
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
