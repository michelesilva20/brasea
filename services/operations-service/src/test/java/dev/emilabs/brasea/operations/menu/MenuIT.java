package dev.emilabs.brasea.operations.menu;

import static dev.emilabs.brasea.operations.menu.MenuTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.menu.MenuTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.menu.MenuTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.menu.MenuTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.menu.MenuTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.menu.MenuTestSupport.Response;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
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
 * Cardápio por unidade sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app
 * (sem SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class MenuIT {

  private static final String MIGRATOR_PASSWORD = "migrator-secret";
  private static final String APP_PASSWORD = "app-secret";
  private static final List<String> TABLES = List.of("menus", "menu_sections", "menu_items", "menu_audit", "menu_idempotency");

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
    MenuTestSupport.bindDecider(tokens, Map.of(orgA, Set.of(unitA1, unitA2), orgB, Set.of(unitB1)));
  }

  private String issue(String subject, UUID organization, MenuTestSupport.Role role, Set<UUID> units) {
    String token = MenuTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migração e privilégios

  @Test
  void migrationV7IsAppliedWithForcedRlsAndNoDelete() throws Exception {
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
        for (String privilege : List.of("DELETE", "TRUNCATE")) {
          assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', '" + privilege + "')"))
              .as(table + " " + privilege).isFalse();
        }
      }
      assertThat(bool(statement, "select rolbypassrls or rolsuper from pg_roles where rolname = 'operations_app'")).isFalse();
      assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations.menu_audit', 'UPDATE')")).isFalse();
      for (String column : List.of("id", "organization_id", "unit_id", "product_id", "created_at")) {
        assertThat(bool(statement,
            "select has_column_privilege('operations_app', 'operations.menu_items', '" + column + "', 'UPDATE')"))
            .as("menu_items." + column).isFalse();
      }
      for (String column : List.of("unit_price_amount", "availability", "position", "removed")) {
        assertThat(bool(statement,
            "select has_column_privilege('operations_app', 'operations.menu_items', '" + column + "', 'UPDATE')"))
            .as("menu_items." + column).isTrue();
      }
    }
  }

  @ParameterizedTest
  @ValueSource(ints = {4, 6})
  void v7UpgradesAnExistingDatabaseAndKeepsTheCatalog(int sourceVersion) throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target(Integer.toString(sourceVersion)).load().migrate().migrationsExecuted).isEqualTo(sourceVersion);
    UUID organization = UUID.randomUUID();
    UUID category = UUID.randomUUID();
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), null, "catalog.manage");
      try (var statement = app.createStatement()) {
        statement.executeUpdate("insert into operations.product_categories (id, organization_id, name, name_key, status,"
            + " created_at, updated_at, version) values ('" + category + "', '" + organization
            + "', 'Bebidas', 'bebidas', 'ACTIVE', now(), now(), 0)");
        statement.executeUpdate("insert into operations.products (id, organization_id, category_id, name, sku,"
            + " base_price_amount, base_price_currency, status, created_at, updated_at, version) values (gen_random_uuid(), '"
            + organization + "', '" + category + "', 'Suco', 'SUCO-1', 9.90, 'BRL', 'ACTIVE', now(), now(), 0)");
      }
      app.commit();
    }
    var upgrade = base.target("7").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(7 - sourceVersion);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("7");
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), UUID.randomUUID(), "menu.read");
      assertThat(count(app, "select count(*) from operations.products")).isEqualTo(1);
      assertThat(count(app, "select count(*) from operations.menu_items")).isZero();
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- inclusão e preço

  @Test
  void ownerAddsProductsIdempotentlyAndTheCatalogPriceIsTheDefault() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String soda = product("Refrigerante", "REFRI", drinks, "6.50");

    Response empty = menu(owner, unitA1, "");
    assertThat(empty.status()).as(empty.body()).isEqualTo(200);
    assertThat(empty.headers().getETag()).isEqualTo("\"0\"");
    assertThat(empty.json()).containsEntry("version", 0).containsEntry("sections", List.of());

    String key = key();
    Response added = add(owner, unitA1, List.of(juice, soda), key);
    assertThat(added.status()).as(added.body()).isEqualTo(201);
    assertThat(added.headers().getFirst("Idempotent-Replayed")).isNull();
    assertThat(added.items()).hasSize(2);
    Map<String, Object> juiceItem = itemOf(added.items(), juice);
    assertThat(juiceItem).containsEntry("priceSource", "CATALOG").containsEntry("unitPrice", null)
        .containsEntry("availability", "AVAILABLE").containsEntry("pauseReason", null).containsEntry("hasRecipe", false)
        .containsEntry("unitId", unitA1.toString()).containsEntry("version", 0);
    assertThat(map(juiceItem.get("effectivePrice"))).containsEntry("amount", "9.90").containsEntry("currency", "BRL");

    Response replay = add(owner, unitA1, List.of(soda, juice), key);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(replay.items()).extracting(line -> line.get("id"))
        .containsExactlyInAnyOrderElementsOf(added.items().stream().map(line -> line.get("id")).toList());
    expect(add(owner, unitA1, List.of(juice), key), 409, "IDEMPOTENCY_CONFLICT");
    expect(add(owner, unitA1, List.of(juice), key()), 409, "PRODUCT_ALREADY_ON_MENU");
    expect(add(owner, unitA1, List.of(UUID.randomUUID().toString()), key()), 404, "PRODUCT_NOT_FOUND");
    expect(add(owner, unitA1, List.of(juice), null), 400, "IDEMPOTENCY_KEY_REQUIRED");
    expect(call(client(), HttpMethod.POST, menuPath(orgA, unitA1) + "/items", owner, Map.of("productIds", List.of()),
        Map.of("Idempotency-Key", key())), 400, "MENU_VALIDATION_FAILED");
    expect(call(client(), HttpMethod.POST, menuPath(orgA, unitA1) + "/items", owner,
        Map.of("productIds", List.of(juice), "price", "1"), Map.of("Idempotency-Key", key())), 400, "MENU_VALIDATION_FAILED");

    Response full = menu(owner, unitA1, "");
    assertThat(full.headers().getETag()).isEqualTo("\"1\"");
    assertThat(sections(full)).hasSize(1);
    assertThat(sections(full).getFirst()).containsEntry("name", "Bebidas").containsEntry("categoryId", drinks);
    assertThat(list(sections(full).getFirst().get("items"))).extracting(line -> line.get("productName"))
        .containsExactly("Suco", "Refrigerante");

    Response summary = get(owner, unitA1, "/summary");
    assertThat(summary.json()).containsEntry("items", 2).containsEntry("paused", 0).containsEntry("withUnitPrice", 0)
        .containsEntry("activeProductsOffMenu", 0).containsEntry("withoutRecipe", 2);
    // A outra unidade continua com o cardápio vazio e vê os dois como candidatos.
    assertThat(sections(menu(owner, unitA2, ""))).isEmpty();
    assertThat(get(owner, unitA2, "/candidates").items()).extracting(line -> line.get("name"))
        .containsExactly("Refrigerante", "Suco");
    assertThat(get(owner, unitA1, "/candidates").items()).isEmpty();
    assertThat(count("select count(*) from operations.menu_audit where organization_id = '" + orgA
        + "' and action = 'MENU_ITEM_ADDED'")).isEqualTo(2);
  }

  @Test
  void unitPriceOverridesTheCatalogUntilClearedWithExactDecimalsAndIfMatch() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String item = add(owner, unitA1, List.of(juice), key()).items().getFirst().get("id").toString();

    expect(price(owner, unitA1, item, "12.00", null), 428, "VERSION_REQUIRED");
    expect(price(owner, unitA1, item, "12.00", "7"), 412, "VERSION_CONFLICT");
    expect(price(owner, unitA1, item, "12.345", "0"), 400, "INVALID_PRICE");
    expect(price(owner, unitA1, item, "0.00", "0"), 400, "INVALID_PRICE");
    expect(price(owner, unitA1, item, "1000000.00", "0"), 400, "INVALID_PRICE");
    expect(call(client(), HttpMethod.PATCH, menuPath(orgA, unitA1) + "/items/" + item, owner,
        "{\"unitPrice\":{\"amount\":12.5,\"currency\":\"BRL\"}}", Map.of("If-Match", "\"0\"")), 400, "INVALID_PRICE");
    expect(price(owner, unitA1, UUID.randomUUID().toString(), "12.00", "0"), 404, "MENU_ITEM_NOT_FOUND");

    Response priced = price(owner, unitA1, item, "12.5", "0");
    assertThat(priced.status()).as(priced.body()).isEqualTo(200);
    assertThat(priced.headers().getETag()).isEqualTo("\"1\"");
    assertThat(priced.json()).containsEntry("priceSource", "UNIT").containsEntry("version", 1);
    assertThat(map(priced.json().get("effectivePrice"))).containsEntry("amount", "12.50");
    assertThat(map(priced.json().get("catalogPrice"))).containsEntry("amount", "9.90");
    // Mesmo preço: sem nova versão.
    assertThat(price(owner, unitA1, item, "12.50", "1").json()).containsEntry("version", 1);

    // Com preço próprio, mudar o catálogo não muda o cardápio.
    catalogPrice(juice, "10.90");
    assertThat(map(itemOf(menu(owner, unitA1, "").json(), juice).get("effectivePrice"))).containsEntry("amount", "12.50");

    Response cleared = call(client(), HttpMethod.PATCH, menuPath(orgA, unitA1) + "/items/" + item, owner,
        "{\"unitPrice\":null}", Map.of("If-Match", "\"1\""));
    assertThat(cleared.status()).as(cleared.body()).isEqualTo(200);
    assertThat(cleared.json()).containsEntry("priceSource", "CATALOG").containsEntry("unitPrice", null);
    // Sem preço próprio, o cardápio acompanha o catálogo (P3).
    catalogPrice(juice, "11.40");
    assertThat(map(itemOf(menu(owner, unitA1, "").json(), juice).get("effectivePrice"))).containsEntry("amount", "11.40");
    assertThat(count("select count(*) from operations.menu_audit where entity_id = '" + item
        + "' and action = 'MENU_ITEM_PRICE_CHANGED'")).isEqualTo(2);
  }

  // ---------------------------------------------------------------- disponibilidade e papéis

  @Test
  void managerPausesAndResumesOnlyInTheAssignedUnitAndCannotBuildTheMenu() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String other = product("Chá", "CHA", drinks, "7.00");
    String item = add(owner, unitA1, List.of(juice), key()).items().getFirst().get("id").toString();
    String itemA2 = add(owner, unitA2, List.of(juice), key()).items().getFirst().get("id").toString();

    String key = key();
    Response paused = pause(manager, unitA1, item, "  Acabou a laranja  ", key);
    assertThat(paused.status()).as(paused.body()).isEqualTo(200);
    assertThat(paused.json()).containsEntry("availability", "PAUSED").containsEntry("pauseReason", "Acabou a laranja")
        .containsEntry("version", 1);
    Response replay = pause(manager, unitA1, item, "Acabou a laranja", key);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(replay.json()).containsEntry("version", 1);
    expect(pause(manager, unitA1, item, "Outro motivo", key), 409, "IDEMPOTENCY_CONFLICT");
    expect(pause(manager, unitA1, item, "x".repeat(121), key()), 400, "MENU_VALIDATION_FAILED");
    // Já pausado com o mesmo motivo: sem nova versão.
    assertThat(pause(manager, unitA1, item, "Acabou a laranja", key()).json()).containsEntry("version", 1);

    Response summary = get(manager, unitA1, "/summary");
    assertThat(summary.json()).containsEntry("paused", 1);
    assertThat(sections(menu(manager, unitA1, "?availability=PAUSED"))).hasSize(1);
    assertThat(sections(menu(manager, unitA1, "?availability=AVAILABLE"))).isEmpty();

    Response resumed = resume(manager, unitA1, item, key());
    assertThat(resumed.json()).containsEntry("availability", "AVAILABLE").containsEntry("pauseReason", null)
        .containsEntry("version", 2);

    expect(pause(manager, unitA2, itemA2, null, key()), 403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(menu(manager, unitA2, ""), 403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(add(manager, unitA1, List.of(other), key()), 403, "ACCESS_DENIED");
    expect(price(manager, unitA1, item, "1.00", "2"), 403, "ACCESS_DENIED");
    expect(remove(manager, unitA1, item, key()), 403, "ACCESS_DENIED");
    expect(get(manager, unitA1, "/candidates"), 403, "ACCESS_DENIED");
    for (String token : List.of(kitchen, cashier)) {
      expect(menu(token, unitA1, ""), 403, "ACCESS_DENIED");
      expect(pause(token, unitA1, item, null, key()), 403, "ACCESS_DENIED");
    }
    // Item de outra unidade não é encontrado pelo caminho da unidade errada.
    expect(pause(owner, unitA1, itemA2, null, key()), 404, "MENU_ITEM_NOT_FOUND");
    assertThat(MenuTestSupport.REQUESTED).contains("menu.read", "menu.manage", "menu.availability");
  }

  // ---------------------------------------------------------------- ordem e remoção

  @Test
  void ownerReordersSectionsAndItemsWithIfMatchAndRemovesLogically() {
    String drinks = category("Bebidas");
    String dishes = category("Pratos");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String tea = product("Chá", "CHA", drinks, "7.00");
    String rice = product("Arroz", "ARROZ", dishes, "20.00");
    List<Map<String, Object>> added = add(owner, unitA1, List.of(juice, tea, rice), key()).items();
    String juiceItem = itemOf(added, juice).get("id").toString();
    String teaItem = itemOf(added, tea).get("id").toString();
    String riceItem = itemOf(added, rice).get("id").toString();
    assertThat(sections(menu(owner, unitA1, ""))).extracting(section -> section.get("name"))
        .containsExactly("Bebidas", "Pratos");

    Map<String, Object> order = Map.of("sections", List.of(
        Map.of("categoryId", dishes, "itemIds", List.of(riceItem)),
        Map.of("categoryId", drinks, "itemIds", List.of(teaItem, juiceItem))));
    expect(reorder(owner, unitA1, order, null), 428, "VERSION_REQUIRED");
    expect(reorder(owner, unitA1, order, "0"), 412, "VERSION_CONFLICT");
    expect(reorder(owner, unitA1, Map.of("sections", List.of(
        Map.of("categoryId", dishes, "itemIds", List.of(riceItem)),
        Map.of("categoryId", drinks, "itemIds", List.of(teaItem)))), "1"), 400, "INVALID_MENU_ORDER");
    expect(reorder(owner, unitA1, Map.of("sections", List.of(
        Map.of("categoryId", drinks, "itemIds", List.of(teaItem, juiceItem, riceItem)))), "1"), 400, "INVALID_MENU_ORDER");
    expect(reorder(manager, unitA1, order, "1"), 403, "ACCESS_DENIED");

    Response reordered = reorder(owner, unitA1, order, "1");
    assertThat(reordered.status()).as(reordered.body()).isEqualTo(200);
    assertThat(reordered.headers().getETag()).isEqualTo("\"2\"");
    Response menu = menu(owner, unitA1, "");
    assertThat(sections(menu)).extracting(section -> section.get("name")).containsExactly("Pratos", "Bebidas");
    assertThat(list(sections(menu).get(1).get("items"))).extracting(line -> line.get("productName"))
        .containsExactly("Chá", "Suco");
    assertThat(sections(menu(owner, unitA1, "?sectionId=" + dishes))).hasSize(1);
    assertThat(sections(menu(owner, unitA1, "?search=ch"))).hasSize(1);

    String key = key();
    Response removed = remove(owner, unitA1, teaItem, key);
    assertThat(removed.status()).as(removed.body()).isEqualTo(204);
    Response replay = remove(owner, unitA1, teaItem, key);
    assertThat(replay.status()).isEqualTo(204);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    expect(remove(owner, unitA1, teaItem, key()), 404, "MENU_ITEM_NOT_FOUND");
    expect(price(owner, unitA1, teaItem, "1.00", "1"), 404, "MENU_ITEM_NOT_FOUND");
    assertThat(menu(owner, unitA1, "").headers().getETag()).isEqualTo("\"3\"");
    assertThat(get(owner, unitA1, "/summary").json()).containsEntry("items", 2).containsEntry("activeProductsOffMenu", 1);
    // A linha removida fica (remoção lógica) e o produto pode voltar como item novo.
    assertThat(count("select count(*) from operations.menu_items where id = '" + teaItem + "' and removed")).isEqualTo(1);
    Response again = add(owner, unitA1, List.of(tea), key());
    assertThat(again.status()).as(again.body()).isEqualTo(201);
    assertThat(again.items().getFirst().get("id")).isNotEqualTo(teaItem);
    assertThat(count("select count(*) from operations.menu_audit where organization_id = '" + orgA
        + "' and action in ('MENU_REORDERED', 'MENU_ITEM_REMOVED')")).isEqualTo(2);
  }

  // ---------------------------------------------------------------- catálogo arquivado (P9)

  @Test
  void archivedProductLeavesEveryMenuAndComesBackWithItsConfiguration() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String tea = product("Chá", "CHA", drinks, "7.00");
    String item = itemOf(add(owner, unitA1, List.of(juice, tea), key()).items(), juice).get("id").toString();
    add(owner, unitA2, List.of(juice), key());
    price(owner, unitA1, item, "13.00", "0");

    Response archived = call(client(), HttpMethod.POST, catalog("/products/" + juice + "/archive"), owner, null,
        Map.of("If-Match", "\"" + productVersion(juice) + "\""));
    assertThat(archived.status()).as(archived.body()).isEqualTo(200);
    for (UUID unit : List.of(unitA1, unitA2)) {
      Response menu = menu(owner, unit, "");
      assertThat(menu.body()).doesNotContain(juice);
    }
    assertThat(get(owner, unitA1, "/summary").json()).containsEntry("items", 1);
    expect(price(owner, unitA1, item, "14.00", "1"), 404, "MENU_ITEM_NOT_FOUND");
    expect(add(owner, unitA1, List.of(juice), key()), 409, "PRODUCT_ARCHIVED");
    assertThat(get(owner, unitA1, "/candidates").items()).isEmpty();

    Response restored = call(client(), HttpMethod.POST, catalog("/products/" + juice + "/reactivate"), owner, null,
        Map.of("If-Match", "\"" + productVersion(juice) + "\""));
    assertThat(restored.status()).as(restored.body()).isEqualTo(200);
    Map<String, Object> back = itemOf(menu(owner, unitA1, "").json(), juice);
    assertThat(back).containsEntry("id", item).containsEntry("priceSource", "UNIT").containsEntry("position", 0);
    assertThat(map(back.get("effectivePrice"))).containsEntry("amount", "13.00");
  }

  // ---------------------------------------------------------------- presença nas unidades

  @Test
  void placementsShowTheUnitsOfAProductWithinTheCallerScope() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    add(owner, unitA1, List.of(juice), key());
    add(owner, unitA2, List.of(juice), key());

    Response all = call(client(), HttpMethod.GET, catalog("/menu-placements?productId=" + juice), owner, null, Map.of());
    assertThat(all.status()).as(all.body()).isEqualTo(200);
    assertThat(all.items()).extracting(line -> line.get("unitId"))
        .containsExactlyInAnyOrder(unitA1.toString(), unitA2.toString());
    Response scoped = call(client(), HttpMethod.GET,
        catalog("/menu-placements?productId=" + juice + "&unitId=" + unitA1), manager, null, Map.of());
    assertThat(scoped.items()).extracting(line -> line.get("unitId")).containsExactly(unitA1.toString());
    expect(call(client(), HttpMethod.GET, catalog("/menu-placements?productId=" + juice), manager, null, Map.of()),
        403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(call(client(), HttpMethod.GET, catalog("/menu-placements"), owner, null, Map.of()), 400, "INVALID_QUERY");
  }

  // ---------------------------------------------------------------- isolamento e falhas

  @Test
  void organizationsAndUnitsAreIsolated() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String item = add(owner, unitA1, List.of(juice), key()).items().getFirst().get("id").toString();

    expect(menu(ownerB, unitA1, ""), 403, "ACCESS_DENIED");
    expect(call(client(), HttpMethod.GET, menuPath(orgA, unitB1), owner, null, Map.of()), 403,
        "BUSINESS_UNIT_NOT_AUTHORIZED");
    expect(call(client(), HttpMethod.POST, menuPath(orgB, unitB1) + "/items", ownerB, Map.of("productIds", List.of(juice)),
        Map.of("Idempotency-Key", key())), 404, "PRODUCT_NOT_FOUND");
    expect(call(client(), HttpMethod.POST, menuPath(orgB, unitB1) + "/items/" + item + "/pause", ownerB, null,
        Map.of("Idempotency-Key", key())), 404, "MENU_ITEM_NOT_FOUND");
    assertThat(sections(menu(owner, unitA2, ""))).isEmpty();
    expect(call(client(), HttpMethod.GET, "/api/v1/operations/organizations/" + orgA + "/units/nao-uuid/menu", owner,
        null, Map.of()), 400, "TENANT_CONTEXT_INVALID");
  }

  @Test
  void identityOutageFailsClosedWithoutWriting() {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    MenuTestSupport.identityDown = true;
    expect(add(owner, unitA1, List.of(juice), key()), 503, "IDENTITY_UNAVAILABLE");
    expect(menu(owner, unitA1, ""), 503, "IDENTITY_UNAVAILABLE");
    MenuTestSupport.identityDown = false;
    assertThat(count("select count(*) from operations.menu_items where organization_id = '" + orgA + "'")).isZero();
    assertThat(count("select count(*) from operations.menu_idempotency where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void rlsSeparatesUnitsLimitsAvailabilityToItsColumnsAndRefusesDelete() throws Exception {
    String drinks = category("Bebidas");
    String juice = product("Suco", "SUCO", drinks, "9.90");
    String item = add(owner, unitA1, List.of(juice), key()).items().getFirst().get("id").toString();
    add(owner, unitA2, List.of(juice), key());
    UUID actor = UUID.randomUUID();

    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      assertThat(count(app, "select count(*) from operations.menu_items")).isZero();
      app.rollback();

      bind(app, orgA, actor, unitA1, "menu.read");
      assertThat(count(app, "select count(*) from operations.menu_items")).isEqualTo(1);
      assertThat(count(app, "select count(*) from operations.menus")).isEqualTo(1);
      assertThat(failsWith(app, "update operations.menu_items set availability = 'PAUSED'")).isEqualTo("OK");
      assertThat(count(app, "select count(*) from operations.menu_items where availability = 'PAUSED'")).isZero();
      app.rollback();

      // Sem unidade, só menu.read lê a organização inteira (o Identity só concede isso ao OWNER).
      bind(app, orgA, actor, null, "menu.read");
      assertThat(count(app, "select count(*) from operations.menu_items")).isEqualTo(2);
      app.rollback();
      bind(app, orgA, actor, null, "costs.read");
      assertThat(count(app, "select count(*) from operations.menu_items")).isZero();
      app.rollback();
      bind(app, orgB, actor, unitA1, "menu.read");
      assertThat(count(app, "select count(*) from operations.menu_items")).isZero();
      app.rollback();

      bind(app, orgA, actor, unitA1, "menu.availability");
      assertThat(failsWith(app, "update operations.menu_items set unit_price_amount = 1.00, unit_price_currency = 'BRL'"
          + " where id = '" + item + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, unitA1, "menu.availability");
      assertThat(failsWith(app, "update operations.menu_items set availability = 'PAUSED', pause_reason = 'Teste'"
          + " where id = '" + item + "'")).isEqualTo("OK");
      app.rollback();

      bind(app, orgA, actor, unitA1, "menu.manage");
      assertThat(failsWith(app, "delete from operations.menu_items where id = '" + item + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, unitA1, "menu.manage");
      assertThat(failsWith(app, "update operations.menu_items set product_id = gen_random_uuid()")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, unitA1, "menu.manage");
      assertThat(failsWith(app, "update operations.menu_items set unit_price_amount = 0.001, unit_price_currency = 'BRL'"
          + " where id = '" + item + "'")).isEqualTo("23514");
      app.rollback();
      bind(app, orgA, actor, unitA1, "menu.read");
      assertThat(failsWith(app, "insert into operations.menus (organization_id, unit_id, version, created_at, updated_at)"
          + " values ('" + orgA + "', '" + unitA1 + "', 0, now(), now())")).isEqualTo("42501");
      app.rollback();
      // Escrever em outra unidade que não a do contexto é recusado pelo WITH CHECK.
      bind(app, orgA, actor, unitA1, "menu.manage");
      assertThat(failsWith(app, "insert into operations.menu_items (id, organization_id, unit_id, product_id, position,"
          + " availability, created_at, updated_at, version) values (gen_random_uuid(), '" + orgA + "', '" + unitA2
          + "', '" + juice + "', 9, 'AVAILABLE', now(), now(), 0)")).isEqualTo("42501");
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- utilidades

  private static void expect(Response response, int status, String code) {
    assertThat(response.status()).as(response.body()).isEqualTo(status);
    assertThat(response.code()).as(response.body()).isEqualTo(code);
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://localhost:" + port).build();
  }

  private static String key() {
    return "key-" + UUID.randomUUID().toString().replace("-", "");
  }

  private String catalog(String path) {
    return "/api/v1/operations/organizations/" + orgA + path;
  }

  private static String menuPath(UUID organization, UUID unit) {
    return "/api/v1/operations/organizations/" + organization + "/units/" + unit + "/menu";
  }

  private Response menu(String token, UUID unit, String query) {
    return call(client(), HttpMethod.GET, menuPath(orgA, unit) + query, token, null, Map.of());
  }

  private Response get(String token, UUID unit, String path) {
    return call(client(), HttpMethod.GET, menuPath(orgA, unit) + path, token, null, Map.of());
  }

  private Response add(String token, UUID unit, List<String> products, String key) {
    Map<String, String> headers = key == null ? Map.of() : Map.of("Idempotency-Key", key);
    return call(client(), HttpMethod.POST, menuPath(orgA, unit) + "/items", token, Map.of("productIds", products), headers);
  }

  private Response price(String token, UUID unit, String item, String amount, String version) {
    Map<String, String> headers = version == null ? Map.of() : Map.of("If-Match", "\"" + version + "\"");
    return call(client(), HttpMethod.PATCH, menuPath(orgA, unit) + "/items/" + item, token,
        Map.of("unitPrice", Map.of("amount", amount, "currency", "BRL")), headers);
  }

  private Response pause(String token, UUID unit, String item, String reason, String key) {
    Map<String, Object> body = new HashMap<>();
    if (reason != null) {
      body.put("reason", reason);
    }
    return call(client(), HttpMethod.POST, menuPath(orgA, unit) + "/items/" + item + "/pause", token, body,
        Map.of("Idempotency-Key", key));
  }

  private Response resume(String token, UUID unit, String item, String key) {
    return call(client(), HttpMethod.POST, menuPath(orgA, unit) + "/items/" + item + "/resume", token, null,
        Map.of("Idempotency-Key", key));
  }

  private Response remove(String token, UUID unit, String item, String key) {
    return call(client(), HttpMethod.POST, menuPath(orgA, unit) + "/items/" + item + "/remove", token, null,
        Map.of("Idempotency-Key", key));
  }

  private Response reorder(String token, UUID unit, Map<String, Object> body, String version) {
    Map<String, String> headers = version == null ? Map.of() : Map.of("If-Match", "\"" + version + "\"");
    return call(client(), HttpMethod.PUT, menuPath(orgA, unit) + "/order", token, body, headers);
  }

  private String category(String name) {
    Response category = call(client(), HttpMethod.POST, catalog("/categories"), owner, Map.of("name", name),
        Map.of("Idempotency-Key", key()));
    assertThat(category.status()).as(category.body()).isEqualTo(201);
    return category.field("id");
  }

  private String product(String name, String sku, String categoryId, String price) {
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    body.put("sku", sku);
    body.put("categoryId", categoryId);
    body.put("basePrice", Map.of("amount", price, "currency", "BRL"));
    Response created = call(client(), HttpMethod.POST, catalog("/products"), owner, body, Map.of("Idempotency-Key", key()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    return created.field("id");
  }

  private long productVersion(String product) {
    Response read = call(client(), HttpMethod.GET, catalog("/products/" + product), owner, null, Map.of());
    assertThat(read.status()).as(read.body()).isEqualTo(200);
    return Long.parseLong(read.headers().getETag().replace("\"", ""));
  }

  private void catalogPrice(String product, String amount) {
    Response updated = call(client(), HttpMethod.PATCH, catalog("/products/" + product), owner,
        Map.of("basePrice", Map.of("amount", amount, "currency", "BRL")),
        Map.of("If-Match", "\"" + productVersion(product) + "\""));
    assertThat(updated.status()).as(updated.body()).isEqualTo(200);
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> sections(Response menu) {
    return (List<Map<String, Object>>) menu.json().get("sections");
  }

  private static Map<String, Object> itemOf(List<Map<String, Object>> items, String product) {
    return items.stream().filter(line -> product.equals(line.get("productId"))).findFirst().orElseThrow();
  }

  /** Item do produto dentro do corpo de GET …/menu. */
  private static Map<String, Object> itemOf(Map<String, Object> menu, String product) {
    List<Map<String, Object>> all = new ArrayList<>();
    for (Object section : list(menu.get("sections"))) {
      all.addAll(list(map(section).get("items")));
    }
    return itemOf(all, product);
  }

  @SuppressWarnings("unchecked")
  private static Map<String, Object> map(Object value) {
    return (Map<String, Object>) value;
  }

  @SuppressWarnings("unchecked")
  private static List<Map<String, Object>> list(Object value) {
    return (List<Map<String, Object>>) value;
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
