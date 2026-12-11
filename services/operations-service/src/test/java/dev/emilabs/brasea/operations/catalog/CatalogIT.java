package dev.emilabs.brasea.operations.catalog;

import static dev.emilabs.brasea.operations.catalog.CatalogTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.catalog.CatalogTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.catalog.CatalogTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.catalog.CatalogTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.catalog.CatalogTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.catalog.CatalogTestSupport.Response;
import dev.emilabs.brasea.operations.foundation.security.OperationsTestJwtConfiguration;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Catálogo real sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app
 * (sem SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class CatalogIT {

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
    registry.add("spring.datasource.hikari.maximum-pool-size", () -> "6");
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

  @Autowired
  private JdbcTemplate jdbc;

  private final UUID orgA = UUID.randomUUID();
  private final UUID orgB = UUID.randomUUID();
  private final UUID unitA1 = UUID.randomUUID();
  private final UUID unitA2 = UUID.randomUUID();
  private final Map<String, String> tokens = new HashMap<>();
  private String owner;
  private String ownerB;
  private String manager;
  private String cashier;
  private String kitchen;

  @BeforeEach
  void members() {
    String run = UUID.randomUUID().toString().substring(0, 8);
    owner = issue("owner-" + run, orgA, OWNER, Set.of());
    ownerB = issue("owner-b-" + run, orgB, OWNER, Set.of());
    manager = issue("manager-" + run, orgA, MANAGER, Set.of(unitA1));
    cashier = issue("cashier-" + run, orgA, CASHIER, Set.of(unitA1));
    kitchen = issue("kitchen-" + run, orgA, KITCHEN, Set.of(unitA2));
    CatalogTestSupport.bindDecider(tokens);
  }

  private String issue(String subject, UUID organization, CatalogTestSupport.Role role, Set<UUID> units) {
    String token = CatalogTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migrations e privilégios

  @Test
  void migrationsAreAppliedAndRuntimeHasMinimalPrivileges() throws Exception {
    assertThat(java.util.Arrays.stream(flyway.info().applied()).filter(info -> info.getVersion() != null)
        .map(info -> info.getVersion().getVersion())).containsExactly("1", "2", "3", "4", "5", "6", "7");
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    try (var connection = admin(); var statement = connection.createStatement()) {
      for (String table : List.of("product_categories", "products", "catalog_audit", "catalog_idempotency")) {
        var rls = statement.executeQuery(
            "select relrowsecurity, relforcerowsecurity, pg_get_userbyid(relowner) from pg_class where oid = 'operations." + table + "'::regclass");
        assertThat(rls.next()).isTrue();
        assertThat(rls.getBoolean(1)).as(table + " rls").isTrue();
        assertThat(rls.getBoolean(2)).as(table + " force").isTrue();
        assertThat(rls.getString(3)).as(table + " owner").isEqualTo("operations_migrator");
        var delete = statement.executeQuery("select has_table_privilege('operations_app', 'operations." + table + "', 'DELETE')");
        delete.next();
        assertThat(delete.getBoolean(1)).as(table + " delete").isFalse();
        var truncate = statement.executeQuery("select has_table_privilege('operations_app', 'operations." + table + "', 'TRUNCATE')");
        truncate.next();
        assertThat(truncate.getBoolean(1)).as(table + " truncate").isFalse();
      }
      for (String column : List.of("organization_id", "id", "created_at")) {
        var update = statement.executeQuery(
            "select has_column_privilege('operations_app', 'operations.products', '" + column + "', 'UPDATE')");
        update.next();
        assertThat(update.getBoolean(1)).as("products." + column).isFalse();
      }
      var audit = statement.executeQuery("select has_table_privilege('operations_app', 'operations.catalog_audit', 'UPDATE')");
      audit.next();
      assertThat(audit.getBoolean(1)).isFalse();
      var flags = statement.executeQuery("select rolsuper, rolbypassrls from pg_roles where rolname = 'operations_app'");
      flags.next();
      assertThat(flags.getBoolean(1)).isFalse();
      assertThat(flags.getBoolean(2)).isFalse();
    }
  }

  @Test
  void v2UpgradesAnExistingV1Database() throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target("1").load().migrate().migrationsExecuted).isEqualTo(1);
    var upgrade = base.target("2").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(1);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("2");
  }

  // ---------------------------------------------------------------- ciclo de vida pela API

  @Test
  void ownerRunsTheFullProductLifecycleWithAuditAndVersions() {
    String categoryId = createCategory(owner, orgA, "Grelhados", "brasa-cat-" + UUID.randomUUID()).field("id");
    Response created = createProduct(owner, orgA, categoryId, "Picanha na brasa", "pic-001", "89.90", key());
    assertThat(created.status()).isEqualTo(201);
    assertThat(created.headers().getETag()).isEqualTo("\"0\"");
    String productId = created.field("id");
    assertThat(created.field("sku")).isEqualTo("PIC-001");
    assertThat(created.json().get("basePrice")).isEqualTo(Map.of("amount", "89.90", "currency", "BRL"));
    assertThat(created.field("categoryName")).isEqualTo("Grelhados");
    assertThat(created.body()).doesNotContain(owner);

    Response read = get(owner, products(orgA) + "/" + productId);
    assertThat(read.status()).isEqualTo(200);
    assertThat(read.headers().getETag()).isEqualTo("\"0\"");
    assertThat(read.headers().getCacheControl()).contains("no-store");

    Response missingVersion = patch(owner, products(orgA) + "/" + productId, null, Map.of("basePrice", price("95.00")));
    assertThat(missingVersion.status()).isEqualTo(428);
    assertThat(missingVersion.code()).isEqualTo("VERSION_REQUIRED");

    Response updated = patch(owner, products(orgA) + "/" + productId, "\"0\"", Map.of("basePrice", price("95.00")));
    assertThat(updated.status()).isEqualTo(200);
    assertThat(updated.field("version")).isEqualTo("1");
    assertThat(updated.headers().getETag()).isEqualTo("\"1\"");

    Response stale = patch(owner, products(orgA) + "/" + productId, "\"0\"", Map.of("name", "Picanha especial"));
    assertThat(stale.status()).isEqualTo(412);
    assertThat(stale.code()).isEqualTo("VERSION_CONFLICT");

    Response unchanged = patch(owner, products(orgA) + "/" + productId, "\"1\"", Map.of("name", " Picanha  na brasa ", "basePrice", price("95")));
    assertThat(unchanged.status()).isEqualTo(200);
    assertThat(unchanged.field("version")).isEqualTo("1");

    Response archived = post(owner, products(orgA) + "/" + productId + "/archive", "\"1\"");
    assertThat(archived.status()).isEqualTo(200);
    assertThat(archived.field("status")).isEqualTo("ARCHIVED");
    assertThat(list(owner, products(orgA) + "?status=ARCHIVED").items()).extracting(item -> item.get("id")).contains(productId);
    assertThat(list(owner, products(orgA)).items()).extracting(item -> item.get("id")).doesNotContain(productId);

    Response reactivated = post(owner, products(orgA) + "/" + productId + "/reactivate", "\"2\"");
    assertThat(reactivated.status()).isEqualTo(200);
    assertThat(reactivated.field("status")).isEqualTo("ACTIVE");
    assertThat(reactivated.field("version")).isEqualTo("3");

    List<Map<String, Object>> audit = asTenant(orgA, CatalogTestSupport.profileOf(subjectOf(owner)), "catalog.read", () -> jdbc.queryForList(
        "select action, array_to_string(changed_fields, ',') as fields, actor_profile_id, correlation_id from operations.catalog_audit where entity_id = ?::uuid order by occurred_at",
        productId));
    assertThat(audit).extracting(row -> row.get("action"))
        .containsExactly("PRODUCT_CREATED", "PRODUCT_UPDATED", "PRODUCT_ARCHIVED", "PRODUCT_REACTIVATED");
    assertThat(audit.get(1).get("fields")).isEqualTo("basePrice");
    assertThat(audit).allSatisfy(row -> assertThat(row.get("actor_profile_id").toString())
        .isEqualTo(CatalogTestSupport.profileOf(subjectOf(owner)).toString()));
    assertThat(audit.get(0).get("correlation_id")).isNotNull();
  }

  @Test
  void listSupportsPaginationSearchFiltersAndControlledSorting() {
    String grill = createCategory(owner, orgA, "Grelhados", key()).field("id");
    String drinks = createCategory(owner, orgA, "Bebidas", key()).field("id");
    createProduct(owner, orgA, grill, "Costela braseada", "CST-10", "72.00", key());
    createProduct(owner, orgA, grill, "Fraldinha", "FRD-20", "64.50", key());
    createProduct(owner, orgA, drinks, "Limonada 100% natural", "LIM_30", "12.00", key());

    Response first = list(owner, products(orgA) + "?size=2&sort=basePrice,desc");
    assertThat(first.json().get("totalElements")).isEqualTo(3);
    assertThat(first.json().get("totalPages")).isEqualTo(2);
    assertThat(first.items()).extracting(item -> item.get("sku")).containsExactly("CST-10", "FRD-20");
    Response second = list(owner, products(orgA) + "?size=2&page=1&sort=basePrice,desc");
    assertThat(second.items()).extracting(item -> item.get("sku")).containsExactly("LIM_30");

    assertThat(list(owner, products(orgA) + "?search=COSTELA").items()).extracting(item -> item.get("sku")).containsExactly("CST-10");
    assertThat(list(owner, products(orgA) + "?search=frd").items()).extracting(item -> item.get("sku")).containsExactly("FRD-20");
    assertThat(list(owner, products(orgA) + "?search=100%").items()).extracting(item -> item.get("sku")).containsExactly("LIM_30");
    assertThat(list(owner, products(orgA) + "?search=_").items()).extracting(item -> item.get("sku")).containsExactly("LIM_30");
    assertThat(list(owner, products(orgA) + "?categoryId=" + drinks).items()).hasSize(1);
    assertThat(list(owner, products(orgA) + "?sort=name").items()).extracting(item -> item.get("name"))
        .containsExactly("Costela braseada", "Fraldinha", "Limonada 100% natural");

    assertThat(get(owner, products(orgA) + "?sort=base_price_amount").code()).isEqualTo("INVALID_QUERY");
    assertThat(get(owner, products(orgA) + "?sort=name;drop").code()).isEqualTo("INVALID_QUERY");
    assertThat(get(owner, products(orgA) + "?size=101").code()).isEqualTo("INVALID_QUERY");
    assertThat(get(owner, products(orgA) + "?page=-1").code()).isEqualTo("INVALID_QUERY");
    assertThat(get(owner, products(orgA) + "?status=DELETED").code()).isEqualTo("INVALID_QUERY");

    Response summary = get(owner, "/api/v1/operations/organizations/" + orgA + "/catalog/summary");
    assertThat(summary.json()).containsEntry("totalProducts", 3).containsEntry("activeProducts", 3).containsEntry("activeCategories", 2);
    Response categories = list(owner, categories(orgA) + "?status=ALL");
    assertThat(categories.items()).extracting(item -> item.get("activeProductCount")).containsExactly(1, 2);
  }

  @Test
  void categoryRulesProtectProductsAndUniqueness() {
    Response category = createCategory(owner, orgA, "Sobremesas", key());
    String categoryId = category.field("id");
    assertThat(createCategory(owner, orgA, "  sobremesas ", key()).code()).isEqualTo("CATEGORY_NAME_CONFLICT");
    assertThat(createCategory(ownerB, orgB, "Sobremesas", key()).status()).isEqualTo(201);

    Response product = createProduct(owner, orgA, categoryId, "Pudim", "PDM-1", "18.00", key());
    assertThat(createProduct(owner, orgA, categoryId, "Pudim 2", "pdm-1", "18.00", key()).code()).isEqualTo("PRODUCT_SKU_CONFLICT");
    String otherCategory = createCategory(ownerB, orgB, "Doces", key()).field("id");
    assertThat(createProduct(ownerB, orgB, otherCategory, "Pudim B", "PDM-1", "18.00", key()).status()).isEqualTo(201);

    Response inUse = post(owner, categories(orgA) + "/" + categoryId + "/archive", "\"0\"");
    assertThat(inUse.status()).isEqualTo(409);
    assertThat(inUse.code()).isEqualTo("CATEGORY_IN_USE");

    String emptyId = createCategory(owner, orgA, "Sazonais", key()).field("id");
    assertThat(post(owner, categories(orgA) + "/" + emptyId + "/archive", "\"0\"").field("status")).isEqualTo("ARCHIVED");
    Response toArchived = createProduct(owner, orgA, emptyId, "Panetone", "PNT-1", "40.00", key());
    assertThat(toArchived.status()).isEqualTo(409);
    assertThat(toArchived.code()).isEqualTo("CATEGORY_ARCHIVED");
    Response move = patch(owner, products(orgA) + "/" + product.field("id"), "\"0\"", Map.of("categoryId", emptyId));
    assertThat(move.code()).isEqualTo("CATEGORY_ARCHIVED");

    Response renamed = patch(owner, categories(orgA) + "/" + categoryId, "\"0\"", Map.of("description", "Doces da casa"));
    assertThat(renamed.field("version")).isEqualTo("1");
    assertThat(post(owner, categories(orgA) + "/" + emptyId + "/reactivate", "\"1\"").field("status")).isEqualTo("ACTIVE");
  }

  // ---------------------------------------------------------------- idempotência

  @Test
  void idempotencyReplaysRejectsMismatchAndRevalidatesAuthorization() {
    String categoryId = createCategory(owner, orgA, "Entradas", key()).field("id");
    String key = key();
    Response first = createProduct(owner, orgA, categoryId, "Pão de alho", "PAO-1", "15.00", key);
    Response replay = createProduct(owner, orgA, categoryId, " Pão de alho ", "pao-1", "15.0", key);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.field("id")).isEqualTo(first.field("id"));
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");

    Response mismatch = createProduct(owner, orgA, categoryId, "Pão de alho", "PAO-1", "16.00", key);
    assertThat(mismatch.status()).isEqualTo(409);
    assertThat(mismatch.code()).isEqualTo("IDEMPOTENCY_CONFLICT");

    assertThat(createProduct(owner, orgA, categoryId, "Sem chave", "SK-0", "1.00", null).code()).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
    assertThat(createProduct(owner, orgA, categoryId, "Curta", "SK-1", "1.00", "short").code()).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");

    CatalogTestSupport.suspend(subjectOf(owner));
    Response suspended = createProduct(owner, orgA, categoryId, "Pão de alho", "PAO-1", "15.00", key);
    assertThat(suspended.status()).isEqualTo(403);
    assertThat(suspended.body()).doesNotContain(first.field("id"));
    CatalogTestSupport.reinstate(subjectOf(owner));

    String categoryB = createCategory(ownerB, orgB, "Entradas", key()).field("id");
    Response otherTenant = createProduct(ownerB, orgB, categoryB, "Pão de alho", "PAO-1", "15.00", key);
    assertThat(otherTenant.status()).isEqualTo(201);
    assertThat(otherTenant.field("id")).isNotEqualTo(first.field("id"));
    assertThat(otherTenant.headers().getFirst("Idempotent-Replayed")).isNull();
  }

  @Test
  void failedCreationDoesNotRecordSuccessAndRollsBackTheClaim() {
    String categoryId = createCategory(owner, orgA, "Massas", key()).field("id");
    createProduct(owner, orgA, categoryId, "Lasanha", "LSN-1", "50.00", key());
    String key = key();
    Response conflict = createProduct(owner, orgA, categoryId, "Lasanha 2", "LSN-1", "50.00", key);
    assertThat(conflict.code()).isEqualTo("PRODUCT_SKU_CONFLICT");
    Integer claims = asTenant(orgA, CatalogTestSupport.profileOf(subjectOf(owner)), "catalog.read", () -> jdbc.queryForObject(
        "select count(*) from operations.catalog_idempotency where idempotency_key = ?", Integer.class, key));
    assertThat(claims).isZero();
    Integer audits = asTenant(orgA, UUID.randomUUID(), "catalog.read", () -> jdbc.queryForObject(
        "select count(*) from operations.catalog_audit where action = 'PRODUCT_CREATED' and correlation_id = ?",
        Integer.class, conflict.headers().getFirst("X-Correlation-Id")));
    assertThat(audits).isZero();
    assertThat(conflict.body()).doesNotContainIgnoringCase("insert").doesNotContainIgnoringCase("constraint");
    Response retry = createProduct(owner, orgA, categoryId, "Lasanha 2", "LSN-2", "50.00", key);
    assertThat(retry.status()).isEqualTo(201);
  }

  @Test
  void concurrentRequestsWithTheSameKeyCreateExactlyOneProduct() throws Exception {
    String categoryId = createCategory(owner, orgA, "Concorrência", key()).field("id");
    String key = key();
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      calls.add(() -> createProduct(owner, orgA, categoryId, "Burger duplo", "BRG-2", "39.90", key));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).allSatisfy(response -> assertThat(response.status()).isEqualTo(201));
    assertThat(responses).extracting(response -> response.field("id")).containsOnly(responses.get(0).field("id"));
    assertThat(list(owner, products(orgA) + "?search=BRG-2").json().get("totalElements")).isEqualTo(1);
  }

  @Test
  void concurrentUpdatesNeverOverwriteSilently() throws Exception {
    String categoryId = createCategory(owner, orgA, "Lanches", key()).field("id");
    String productId = createProduct(owner, orgA, categoryId, "Misto quente", "MST-1", "14.00", key()).field("id");
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      String value = "1" + (5 + i) + ".00";
      calls.add(() -> patch(owner, products(orgA) + "/" + productId, "\"0\"", Map.of("basePrice", price(value))));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).filteredOn(response -> response.status() == 200).hasSize(1);
    assertThat(responses).filteredOn(response -> response.status() == 412).hasSize(3);
    assertThat(get(owner, products(orgA) + "/" + productId).field("version")).isEqualTo("1");
  }

  // ---------------------------------------------------------------- autorização e isolamento

  @Test
  void roleMatrixIsEnforcedByTheServer() {
    String categoryId = createCategory(owner, orgA, "Pratos", key()).field("id");
    String productId = createProduct(owner, orgA, categoryId, "Feijoada", "FJD-1", "59.00", key()).field("id");

    assertThat(list(manager, products(orgA) + "?unitId=" + unitA1).items()).extracting(item -> item.get("id")).contains(productId);
    assertThat(get(manager, products(orgA)).code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    assertThat(get(manager, products(orgA) + "?unitId=" + unitA2).code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    Response managerWrite = call(client(), HttpMethod.POST, products(orgA) + "?unitId=" + unitA1, manager,
        productBody(categoryId, "Tentativa", "MGR-1", "10.00"), Map.of("Idempotency-Key", key()));
    assertThat(managerWrite.status()).isEqualTo(403);
    assertThat(managerWrite.code()).isEqualTo("ACCESS_DENIED");
    assertThat(call(client(), HttpMethod.PATCH, products(orgA) + "/" + productId + "?unitId=" + unitA1, manager,
        Map.of("name", "Alterado"), Map.of("If-Match", "\"0\"")).status()).isEqualTo(403);
    assertThat(get(cashier, products(orgA) + "?unitId=" + unitA1).status()).isEqualTo(403);
    assertThat(get(kitchen, products(orgA) + "?unitId=" + unitA2).status()).isEqualTo(403);
    assertThat(call(client(), HttpMethod.POST, categories(orgA) + "?unitId=" + unitA1, cashier, Map.of("name", "Caixa"),
        Map.of("Idempotency-Key", key())).status()).isEqualTo(403);

    CatalogTestSupport.suspend(subjectOf(manager));
    assertThat(get(manager, products(orgA) + "?unitId=" + unitA1).status()).isEqualTo(403);
    CatalogTestSupport.reinstate(subjectOf(manager));
    assertThat(get(manager, products(orgA) + "?unitId=" + unitA1).status()).isEqualTo(200);

    assertThat(get(owner, products(orgA) + "/" + productId).field("version")).as("manager tentou alterar").isEqualTo("0");
  }

  @Test
  void tenantsNeverSeeOrTouchEachOthersCatalog() {
    String categoryA = createCategory(owner, orgA, "Exclusiva A", key()).field("id");
    String productA = createProduct(owner, orgA, categoryA, "Produto A", "ISO-A", "10.00", key()).field("id");

    assertThat(get(ownerB, products(orgA)).status()).isEqualTo(403);
    assertThat(get(ownerB, products(orgB) + "/" + productA).code()).isEqualTo("PRODUCT_NOT_FOUND");
    assertThat(get(ownerB, categories(orgB) + "/" + categoryA).code()).isEqualTo("CATEGORY_NOT_FOUND");
    assertThat(list(ownerB, products(orgB) + "?status=ALL&search=ISO-A").json().get("totalElements")).isEqualTo(0);
    Response stolenCategory = createProduct(ownerB, orgB, categoryA, "Invasor", "INV-1", "10.00", key());
    assertThat(stolenCategory.code()).isEqualTo("CATEGORY_NOT_FOUND");
    assertThat(patch(ownerB, products(orgB) + "/" + productA, "\"0\"", Map.of("name", "Invadido")).code()).isEqualTo("PRODUCT_NOT_FOUND");
    assertThat(post(ownerB, products(orgB) + "/" + productA + "/archive", "\"0\"").code()).isEqualTo("PRODUCT_NOT_FOUND");
    Response summaryB = get(ownerB, "/api/v1/operations/organizations/" + orgB + "/catalog/summary");
    assertThat(summaryB.json().get("totalProducts")).isEqualTo(0);
    assertThat(get(owner, products(orgA) + "/" + productA).field("name")).isEqualTo("Produto A");
  }

  @Test
  void massAssignmentMalformedInputAndTokensAreRejected() {
    String categoryId = createCategory(owner, orgA, "Validação", key()).field("id");
    Map<String, Object> forged = new HashMap<>(productBody(categoryId, "Forjado", "FRG-1", "10.00"));
    forged.put("organizationId", orgB.toString());
    Response massAssignment = call(client(), HttpMethod.POST, products(orgA), owner, forged, Map.of("Idempotency-Key", key()));
    assertThat(massAssignment.status()).isEqualTo(400);
    assertThat(massAssignment.code()).isEqualTo("PRODUCT_VALIDATION_FAILED");
    String productId = createProduct(owner, orgA, categoryId, "Legítimo", "LGT-1", "10.00", key()).field("id");
    for (String field : List.of("status", "version", "id", "organizationId", "createdAt")) {
      assertThat(patch(owner, products(orgA) + "/" + productId, "\"0\"", Map.of(field, "x")).status()).as(field).isEqualTo(400);
    }
    assertThat(call(client(), HttpMethod.POST, products(orgA), owner, "{not json", Map.of("Idempotency-Key", key())).code())
        .isEqualTo("MALFORMED_REQUEST");
    Map<String, Object> numeric = new HashMap<>(productBody(categoryId, "Numérico", "NUM-1", "10.00"));
    numeric.put("basePrice", Map.of("amount", 10.5, "currency", "BRL"));
    assertThat(call(client(), HttpMethod.POST, products(orgA), owner, numeric, Map.of("Idempotency-Key", key())).status()).isEqualTo(400);
    assertThat(createProduct(owner, orgA, categoryId, "Caro", "CR-1", "10.999", key()).code()).isEqualTo("PRODUCT_VALIDATION_FAILED");
    assertThat(createProduct(owner, orgA, categoryId, "Grátis", "GR-1", "0.00", key()).code()).isEqualTo("PRODUCT_VALIDATION_FAILED");
    assertThat(get(owner, products(orgA) + "/not-a-uuid").code()).isEqualTo("PRODUCT_NOT_FOUND");
    assertThat(get(owner, "/api/v1/operations/organizations/not-a-uuid/products").code()).isEqualTo("TENANT_CONTEXT_INVALID");

    String wrongAudience = OperationsTestJwtConfiguration.token("x", List.of("brasea-identity"), Instant.now().plusSeconds(60));
    assertThat(get(wrongAudience, products(orgA)).status()).isEqualTo(401);
    assertThat(get(null, products(orgA)).status()).isEqualTo(401);
    Response forgedHeaders = call(client(), HttpMethod.GET, products(orgB), owner, null,
        Map.of("X-Organization-Id", orgB.toString(), "Brasea-Actor-Token", ownerB, "X-User-Id", "forged"));
    assertThat(forgedHeaders.status()).isEqualTo(403);
  }

  @Test
  void identityUnavailableFailsClosedWithoutWriting() {
    String categoryId = createCategory(owner, orgA, "Indisponível", key()).field("id");
    CatalogTestSupport.identityDown = true;
    Response down = createProduct(owner, orgA, categoryId, "Sem identity", "IDN-1", "10.00", key());
    assertThat(down.status()).isEqualTo(503);
    assertThat(down.code()).isEqualTo("IDENTITY_UNAVAILABLE");
    assertThat(get(owner, products(orgA)).status()).isEqualTo(503);
    CatalogTestSupport.identityDown = false;
    assertThat(list(owner, products(orgA) + "?search=IDN-1").json().get("totalElements")).isEqualTo(0);
  }

  // ---------------------------------------------------------------- RLS direto com operations_app

  @Test
  void rlsIsolatesRealCatalogTablesForTheRuntimeRole() throws Exception {
    String categoryA = createCategory(owner, orgA, "RLS A", key()).field("id");
    createProduct(owner, orgA, categoryA, "RLS produto", "RLS-1", "10.00", key());
    String categoryB = createCategory(ownerB, orgB, "RLS B", key()).field("id");
    UUID profile = UUID.randomUUID();

    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      assertThat(count(app, "select count(*) from operations.products")).isZero();
      assertThat(count(app, "select count(*) from operations.product_categories")).isZero();
      assertThat(failsWith(app, "insert into operations.product_categories values (gen_random_uuid(), '" + orgA
          + "', 'Sem contexto', 'sem contexto', null, 'ACTIVE', now(), now(), 0)")).isEqualTo("42501");
      app.rollback();

      bind(app, orgA, profile, "garbage");
      assertThat(count(app, "select count(*) from operations.products where organization_id = '" + orgB + "'")).isZero();
      assertThat(count(app, "select count(*) from operations.products")).isPositive();
      assertThat(failsWith(app, "insert into operations.product_categories values (gen_random_uuid(), '" + orgA
          + "', 'Leitura', 'leitura', null, 'ACTIVE', now(), now(), 0)")).isEqualTo("42501");
      app.rollback();

      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, "insert into operations.product_categories values (gen_random_uuid(), '" + orgB
          + "', 'Outro tenant', 'outro tenant', null, 'ACTIVE', now(), now(), 0)")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, "update operations.products set organization_id = '" + orgB + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, "delete from operations.products")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, "insert into operations.products values (gen_random_uuid(), '" + orgA + "', '" + categoryB
          + "', 'Cruzado', null, 'CRZ-1', 10.00, 'BRL', 'ACTIVE', now(), now(), 0)")).isIn("23503", "P0001");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, "update operations.catalog_audit set action = 'PRODUCT_CREATED'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      try (var statement = app.createStatement()) {
        assertThat(statement.executeUpdate("update operations.products set name = name where organization_id = '" + orgB + "'")).isZero();
      }
      app.commit();

      assertThat(count(app, "select count(*) from operations.products")).as("after commit").isZero();
      try (var statement = app.createStatement()) {
        statement.execute("select set_config('brasea.organization_id', 'not-a-uuid', true)");
        assertThat(failsWith(app, "select count(*) from operations.products")).isEqualTo("22P02");
      }
      app.rollback();
      assertThat(count(app, "select count(*) from operations.products")).as("after rollback").isZero();
      app.rollback();
    }
  }

  @Test
  void databaseClosesTheRaceBetweenArchivingACategoryAndAssigningAProduct() throws Exception {
    String categoryId = createCategory(owner, orgA, "Corrida", key()).field("id");
    UUID profile = UUID.randomUUID();
    try (Connection writer = runtime(); Connection archiver = runtime()) {
      writer.setAutoCommit(false);
      archiver.setAutoCommit(false);
      bind(writer, orgA, profile, "catalog.manage");
      bind(archiver, orgA, profile, "catalog.manage");
      try (var statement = writer.createStatement()) {
        statement.executeUpdate("insert into operations.products values (gen_random_uuid(), '" + orgA + "', '" + categoryId
            + "', 'Concorrente', null, 'RACE-1', 10.00, 'BRL', 'ACTIVE', now(), now(), 0)");
      }
      ExecutorService executor = Executors.newSingleThreadExecutor();
      Future<String> archive = executor.submit(() -> failsWith(archiver,
          "update operations.product_categories set status = 'ARCHIVED', version = version + 1 where id = '" + categoryId + "'"));
      Thread.sleep(500);
      assertThat(archive.isDone()).as("archive must wait for the product transaction").isFalse();
      writer.commit();
      assertThat(archive.get(10, TimeUnit.SECONDS)).isEqualTo("P0001");
      archiver.rollback();
      executor.shutdownNow();
    }
    try (Connection archiver = runtime(); Connection writer = runtime()) {
      archiver.setAutoCommit(false);
      writer.setAutoCommit(false);
      String emptyId = createCategory(owner, orgA, "Corrida inversa", key()).field("id");
      bind(archiver, orgA, profile, "catalog.manage");
      bind(writer, orgA, profile, "catalog.manage");
      try (var statement = archiver.createStatement()) {
        assertThat(statement.executeUpdate("update operations.product_categories set status = 'ARCHIVED', version = version + 1 where id = '"
            + emptyId + "'")).isEqualTo(1);
      }
      ExecutorService executor = Executors.newSingleThreadExecutor();
      Future<String> insert = executor.submit(() -> failsWith(writer, "insert into operations.products values (gen_random_uuid(), '"
          + orgA + "', '" + emptyId + "', 'Atrasado', null, 'RACE-2', 10.00, 'BRL', 'ACTIVE', now(), now(), 0)"));
      Thread.sleep(500);
      assertThat(insert.isDone()).isFalse();
      archiver.commit();
      assertThat(insert.get(10, TimeUnit.SECONDS)).isEqualTo("P0001");
      writer.rollback();
      executor.shutdownNow();
    }
  }

  // ---------------------------------------------------------------- utilidades

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private static String products(UUID organization) {
    return "/api/v1/operations/organizations/" + organization + "/products";
  }

  private static String categories(UUID organization) {
    return "/api/v1/operations/organizations/" + organization + "/categories";
  }

  private static String key() {
    return "test-" + UUID.randomUUID().toString().replace("-", "");
  }

  private static Map<String, String> price(String amount) {
    return Map.of("amount", amount, "currency", "BRL");
  }

  private static Map<String, Object> productBody(String categoryId, String name, String sku, String amount) {
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    body.put("sku", sku);
    body.put("categoryId", categoryId);
    body.put("basePrice", price(amount));
    return body;
  }

  private Response createCategory(String token, UUID organization, String name, String key) {
    return call(client(), HttpMethod.POST, categories(organization), token, Map.of("name", name), Map.of("Idempotency-Key", key));
  }

  private Response createProduct(String token, UUID organization, String categoryId, String name, String sku, String amount, String key) {
    Map<String, String> headers = key == null ? Map.of() : Map.of("Idempotency-Key", key);
    Object category = categoryId == null ? UUID.randomUUID().toString() : categoryId;
    return call(client(), HttpMethod.POST, products(organization), token, productBody(category.toString(), name, sku, amount), headers);
  }

  private Response get(String token, String path) {
    return call(client(), HttpMethod.GET, path, token, null, Map.of());
  }

  private Response list(String token, String path) {
    Response response = get(token, path);
    assertThat(response.status()).as(response.body()).isEqualTo(200);
    return response;
  }

  private Response patch(String token, String path, String ifMatch, Map<String, ?> body) {
    return call(client(), HttpMethod.PATCH, path, token, body, ifMatch == null ? Map.of() : Map.of("If-Match", ifMatch));
  }

  private Response post(String token, String path, String ifMatch) {
    return call(client(), HttpMethod.POST, path, token, null, ifMatch == null ? Map.of() : Map.of("If-Match", ifMatch));
  }

  private String subjectOf(String token) {
    return tokens.entrySet().stream().filter(entry -> entry.getValue().equals(token)).findFirst().orElseThrow().getKey();
  }

  private <T> T asTenant(UUID organization, UUID profile, String permission, java.util.function.Supplier<T> work) {
    var tx = new org.springframework.transaction.support.TransactionTemplate(
        new org.springframework.jdbc.datasource.DataSourceTransactionManager(jdbc.getDataSource()));
    return tx.execute(status -> {
      jdbc.queryForObject("select set_config('brasea.organization_id', ?, true)", String.class, organization.toString());
      jdbc.queryForObject("select set_config('brasea.profile_id', ?, true)", String.class, profile.toString());
      jdbc.queryForObject("select set_config('brasea.permission', ?, true)", String.class, permission);
      return work.get();
    });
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
      responses.add(future.get(30, TimeUnit.SECONDS));
    }
    executor.shutdownNow();
    return responses;
  }

  private static Connection admin() throws SQLException {
    return DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
  }

  private static Connection runtime() throws SQLException {
    return DriverManager.getConnection(postgres.getJdbcUrl(), "operations_app", APP_PASSWORD);
  }

  private static void bind(Connection connection, UUID organization, UUID profile, String permission) throws SQLException {
    try (var statement = connection.prepareStatement(
        "select set_config('brasea.organization_id', ?, true), set_config('brasea.profile_id', ?, true), set_config('brasea.permission', ?, true)")) {
      statement.setString(1, organization.toString());
      statement.setString(2, profile.toString());
      statement.setString(3, permission);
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
