package dev.emilabs.brasea.operations.ingredients;

import static dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.foundation.security.OperationsTestJwtConfiguration;
import dev.emilabs.brasea.operations.ingredients.IngredientTestSupport.Response;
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
 * Ingredientes reais sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app
 * (sem SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class IngredientIT {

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
    IngredientTestSupport.bindDecider(tokens);
  }

  private String issue(String subject, UUID organization, IngredientTestSupport.Role role, Set<UUID> units) {
    String token = IngredientTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migrations e privilégios

  @Test
  void migrationV3IsAppliedAndRuntimeHasMinimalPrivileges() throws Exception {
    assertThat(java.util.Arrays.stream(flyway.info().applied()).filter(info -> info.getVersion() != null)
        .map(info -> info.getVersion().getVersion())).containsExactly("1", "2", "3", "4", "5", "6", "7");
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    try (var connection = admin(); var statement = connection.createStatement()) {
      for (String table : List.of("ingredient_categories", "ingredients", "ingredient_audit", "ingredient_idempotency")) {
        var rls = statement.executeQuery(
            "select relrowsecurity, relforcerowsecurity, pg_get_userbyid(relowner) from pg_class where oid = 'operations." + table + "'::regclass");
        assertThat(rls.next()).isTrue();
        assertThat(rls.getBoolean(1)).as(table + " rls").isTrue();
        assertThat(rls.getBoolean(2)).as(table + " force").isTrue();
        assertThat(rls.getString(3)).as(table + " owner").isEqualTo("operations_migrator");
        for (String privilege : List.of("DELETE", "TRUNCATE")) {
          var denied = statement.executeQuery(
              "select has_table_privilege('operations_app', 'operations." + table + "', '" + privilege + "')");
          denied.next();
          assertThat(denied.getBoolean(1)).as(table + " " + privilege).isFalse();
        }
      }
      for (String column : List.of("organization_id", "id", "created_at", "measurement_dimension")) {
        var update = statement.executeQuery(
            "select has_column_privilege('operations_app', 'operations.ingredients', '" + column + "', 'UPDATE')");
        update.next();
        assertThat(update.getBoolean(1)).as("ingredients." + column).isFalse();
      }
      var audit = statement.executeQuery("select has_table_privilege('operations_app', 'operations.ingredient_audit', 'UPDATE')");
      audit.next();
      assertThat(audit.getBoolean(1)).isFalse();
      var flags = statement.executeQuery("select rolsuper, rolbypassrls from pg_roles where rolname = 'operations_app'");
      flags.next();
      assertThat(flags.getBoolean(1)).isFalse();
      assertThat(flags.getBoolean(2)).isFalse();
    }
  }

  @Test
  void v3UpgradesAnExistingV2DatabaseWithoutTouchingTheCatalog() throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target("2").load().migrate().migrationsExecuted).isEqualTo(2);
    // Dado do catálogo existente antes da V3 (inserido com contexto e permissão de catálogo).
    UUID organization = UUID.randomUUID();
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), "catalog.manage");
      try (var statement = app.createStatement()) {
        statement.executeUpdate("insert into operations.product_categories values (gen_random_uuid(), '" + organization
            + "', 'Antes da V3', 'antes da v3', null, 'ACTIVE', now(), now(), 0)");
      }
      app.commit();
    }
    var upgrade = base.target("3").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(1);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("3");
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), "catalog.read");
      assertThat(count(app, "select count(*) from operations.product_categories")).isEqualTo(1);
      assertThat(count(app, "select count(*) from operations.ingredients")).isZero();
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- ciclo de vida pela API

  @Test
  void ownerRunsTheFullIngredientLifecycleWithAuditAndVersions() {
    String categoryId = createCategory(owner, orgA, "Secos", key()).field("id");
    Response created = createIngredient(owner, orgA, body("Farinha de trigo", " far-01 ", categoryId, "MASS", "KG"), key());
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    assertThat(created.headers().getETag()).isEqualTo("\"0\"");
    String id = created.field("id");
    assertThat(created.field("code")).isEqualTo("FAR-01");
    assertThat(created.field("measurementDimension")).isEqualTo("MASS");
    assertThat(created.field("baseUnit")).isEqualTo("KG");
    assertThat(created.field("categoryName")).isEqualTo("Secos");
    assertThat(created.field("status")).isEqualTo("ACTIVE");
    assertThat(created.json()).doesNotContainKeys("stock", "cost", "supplier", "quantity");
    assertThat(created.body()).doesNotContain(owner);

    Response read = get(owner, ingredients(orgA) + "/" + id);
    assertThat(read.status()).isEqualTo(200);
    assertThat(read.headers().getETag()).isEqualTo("\"0\"");
    assertThat(read.headers().getCacheControl()).contains("no-store");

    assertThat(patch(owner, ingredients(orgA) + "/" + id, null, Map.of("baseUnit", "G")).code()).isEqualTo("VERSION_REQUIRED");
    Response updated = patch(owner, ingredients(orgA) + "/" + id, "\"0\"", Map.of("baseUnit", "G"));
    assertThat(updated.status()).isEqualTo(200);
    assertThat(updated.field("baseUnit")).isEqualTo("G");
    assertThat(updated.field("measurementDimension")).isEqualTo("MASS");
    assertThat(updated.headers().getETag()).isEqualTo("\"1\"");

    assertThat(patch(owner, ingredients(orgA) + "/" + id, "\"0\"", Map.of("name", "Outro")).status()).isEqualTo(412);

    Response unchanged = patch(owner, ingredients(orgA) + "/" + id, "\"1\"",
        Map.of("name", "  Farinha   de trigo ", "code", "far-01", "baseUnit", "G"));
    assertThat(unchanged.status()).isEqualTo(200);
    assertThat(unchanged.field("version")).isEqualTo("1");

    Map<String, Object> clear = new HashMap<>();
    clear.put("code", null);
    clear.put("categoryId", null);
    Response cleared = patch(owner, ingredients(orgA) + "/" + id, "\"1\"", clear);
    assertThat(cleared.field("code")).isNull();
    assertThat(cleared.field("categoryId")).isNull();
    assertThat(cleared.field("version")).isEqualTo("2");

    Response archived = post(owner, ingredients(orgA) + "/" + id + "/archive", "\"2\"");
    assertThat(archived.field("status")).isEqualTo("ARCHIVED");
    assertThat(list(owner, ingredients(orgA) + "?status=ARCHIVED").items()).extracting(item -> item.get("id")).contains(id);
    assertThat(list(owner, ingredients(orgA)).items()).extracting(item -> item.get("id")).doesNotContain(id);
    assertThat(post(owner, ingredients(orgA) + "/" + id + "/archive", "\"3\"").field("version")).as("arquivar de novo").isEqualTo("3");

    Response reactivated = post(owner, ingredients(orgA) + "/" + id + "/reactivate", "\"3\"");
    assertThat(reactivated.field("status")).isEqualTo("ACTIVE");
    assertThat(reactivated.field("version")).isEqualTo("4");

    List<Map<String, Object>> audit = asTenant(orgA, IngredientTestSupport.profileOf(subjectOf(owner)), "ingredients.read",
        () -> jdbc.queryForList("select action, array_to_string(changed_fields, ',') as fields, actor_profile_id, correlation_id "
            + "from operations.ingredient_audit where entity_id = ?::uuid order by occurred_at", id));
    assertThat(audit).extracting(row -> row.get("action")).containsExactly(
        "INGREDIENT_CREATED", "INGREDIENT_UPDATED", "INGREDIENT_UPDATED", "INGREDIENT_ARCHIVED", "INGREDIENT_REACTIVATED");
    assertThat(audit.get(0).get("fields")).isEqualTo("name,measurementDimension,baseUnit,status,code,categoryId");
    assertThat(audit.get(1).get("fields")).isEqualTo("baseUnit");
    assertThat(audit.get(2).get("fields")).isEqualTo("code,categoryId");
    assertThat(audit).allSatisfy(row -> assertThat(row.get("actor_profile_id").toString())
        .isEqualTo(IngredientTestSupport.profileOf(subjectOf(owner)).toString()));
    assertThat(audit.get(0).get("correlation_id")).isNotNull();
    assertThat(IngredientTestSupport.REQUESTED).containsOnly("ingredients.read", "ingredients.manage");
  }

  @Test
  void measurementDimensionIsValidatedAndImmutable() {
    Response wrongUnit = createIngredient(owner, orgA, body("Leite integral", null, null, "MASS", "L"), key());
    assertThat(wrongUnit.status()).isEqualTo(400);
    assertThat(wrongUnit.code()).isEqualTo("INCOMPATIBLE_UNIT");
    assertThat(createIngredient(owner, orgA, body("Ovo", null, null, "COUNT", "G"), key()).code()).isEqualTo("INCOMPATIBLE_UNIT");
    assertThat(createIngredient(owner, orgA, body("Caixa", null, null, "COUNT", "CX"), key()).code())
        .isEqualTo("INGREDIENT_VALIDATION_FAILED");
    assertThat(createIngredient(owner, orgA, body("Peso", null, null, "WEIGHT", "KG"), key()).code())
        .isEqualTo("INGREDIENT_VALIDATION_FAILED");
    assertThat(createIngredient(owner, orgA, body("Sem unidade", null, null, "MASS", null), key()).status()).isEqualTo(400);

    Response milk = createIngredient(owner, orgA, body("Leite integral", null, null, "VOLUME", "L"), key());
    Response egg = createIngredient(owner, orgA, body("Ovo caipira", null, null, "COUNT", "UNIT"), key());
    assertThat(milk.status()).isEqualTo(201);
    assertThat(egg.status()).isEqualTo(201);
    assertThat(egg.field("categoryId")).isNull();

    String milkPath = ingredients(orgA) + "/" + milk.field("id");
    Response crossDimension = patch(owner, milkPath, "\"0\"", Map.of("baseUnit", "KG"));
    assertThat(crossDimension.status()).isEqualTo(409);
    assertThat(crossDimension.code()).isEqualTo("MEASUREMENT_DIMENSION_IMMUTABLE");
    Response dimensionField = patch(owner, milkPath, "\"0\"", Map.of("measurementDimension", "MASS"));
    assertThat(dimensionField.status()).isEqualTo(400);
    assertThat(patch(owner, milkPath, "\"0\"", Map.of("baseUnit", "ML")).field("baseUnit")).isEqualTo("ML");
    Response stored = get(owner, milkPath);
    assertThat(stored.field("measurementDimension")).isEqualTo("VOLUME");
    assertThat(stored.field("version")).isEqualTo("1");
  }

  @Test
  void listSupportsPaginationSearchFiltersAndControlledSorting() {
    String dairy = createCategory(owner, orgA, "Laticínios", key()).field("id");
    String produce = createCategory(owner, orgA, "Hortifruti", key()).field("id");
    createIngredient(owner, orgA, body("Manteiga", "LAT-1", dairy, "MASS", "G"), key());
    createIngredient(owner, orgA, body("Creme de leite", "LAT-2", dairy, "VOLUME", "ML"), key());
    createIngredient(owner, orgA, body("Queijo 100%_curado", "LAT_3", dairy, "MASS", "KG"), key());
    createIngredient(owner, orgA, body("Limão", "HRT-1", produce, "COUNT", "UNIT"), key());
    String archivedId = createIngredient(owner, orgA, body("Tomate", "HRT-2", produce, "MASS", "KG"), key()).field("id");
    post(owner, ingredients(orgA) + "/" + archivedId + "/archive", "\"0\"");

    Response page0 = list(owner, ingredients(orgA) + "?size=2&page=0&sort=name,asc");
    assertThat(page0.json().get("totalElements")).isEqualTo(4);
    assertThat(page0.json().get("totalPages")).isEqualTo(2);
    assertThat(page0.items()).extracting(item -> item.get("name")).containsExactly("Creme de leite", "Limão");
    assertThat(list(owner, ingredients(orgA) + "?size=2&page=1&sort=name,asc").items()).extracting(item -> item.get("name"))
        .containsExactly("Manteiga", "Queijo 100%_curado");
    assertThat(list(owner, ingredients(orgA) + "?search=lat-").items()).hasSize(2);
    assertThat(list(owner, ingredients(orgA) + "?search=100%").items()).extracting(item -> item.get("name"))
        .containsExactly("Queijo 100%_curado");
    assertThat(list(owner, ingredients(orgA) + "?search=_").items()).extracting(item -> item.get("code")).containsExactly("LAT_3");
    assertThat(list(owner, ingredients(orgA) + "?categoryId=" + produce).items()).hasSize(1);
    assertThat(list(owner, ingredients(orgA) + "?categoryId=" + produce + "&status=ALL").items()).hasSize(2);
    assertThat(list(owner, ingredients(orgA) + "?dimension=MASS").items()).extracting(item -> item.get("name"))
        .containsExactly("Manteiga", "Queijo 100%_curado");
    assertThat(list(owner, ingredients(orgA) + "?baseUnit=KG&status=ALL").items()).hasSize(2);
    assertThat(list(owner, ingredients(orgA) + "?dimension=VOLUME&categoryId=" + dairy).items()).hasSize(1);
    assertThat(list(owner, ingredients(orgA) + "?sort=code,desc").items()).extracting(item -> item.get("code"))
        .containsExactly("LAT_3", "LAT-2", "LAT-1", "HRT-1");
    for (String invalid : List.of("sort=stock", "sort=name,up", "dimension=WEIGHT", "baseUnit=OZ", "status=DELETED", "size=101",
        "page=-1", "categoryId=nope")) {
      assertThat(get(owner, ingredients(orgA) + "?" + invalid).code()).as(invalid).isEqualTo("INVALID_QUERY");
    }

    Response summary = get(owner, ingredients(orgA) + "/summary");
    assertThat(summary.status()).isEqualTo(200);
    assertThat(summary.json()).containsEntry("totalIngredients", 5).containsEntry("activeIngredients", 4)
        .containsEntry("archivedIngredients", 1).containsEntry("activeCategories", 2);
    assertThat(summary.json().get("activeByDimension")).isEqualTo(Map.of("MASS", 2, "VOLUME", 1, "COUNT", 1));

    Response categories = list(owner, categories(orgA) + "?sort=name,asc");
    assertThat(categories.items()).extracting(item -> item.get("name")).containsExactly("Hortifruti", "Laticínios");
    assertThat(categories.items()).extracting(item -> item.get("activeIngredientCount")).containsExactly(1, 3);
  }

  @Test
  void categoryAndUniquenessRulesProtectIngredients() {
    String categoryId = createCategory(owner, orgA, "Temperos", key()).field("id");
    assertThat(createCategory(owner, orgA, "  TEMPEROS ", key()).code()).isEqualTo("INGREDIENT_CATEGORY_NAME_CONFLICT");
    String saltId = createIngredient(owner, orgA, body("Sal grosso", "SAL-1", categoryId, "MASS", "KG"), key()).field("id");
    assertThat(createIngredient(owner, orgA, body("sal  GROSSO", null, null, "MASS", "G"), key()).code())
        .isEqualTo("INGREDIENT_NAME_CONFLICT");
    assertThat(createIngredient(owner, orgA, body("Sal fino", "sal-1", null, "MASS", "G"), key()).code())
        .isEqualTo("INGREDIENT_CODE_CONFLICT");
    assertThat(createIngredient(owner, orgA, body("Pimenta", null, null, "MASS", "G"), key()).status()).isEqualTo(201);
    assertThat(createIngredient(owner, orgA, body("Cominho", null, null, "MASS", "G"), key()).status())
        .as("vários ingredientes sem código").isEqualTo(201);
    String categoryB = createCategory(ownerB, orgB, "Temperos", key()).field("id");
    assertThat(createIngredient(ownerB, orgB, body("Sal grosso", "SAL-1", categoryB, "MASS", "KG"), key()).status())
        .as("mesmo nome e código em outro tenant").isEqualTo(201);

    Response inUse = post(owner, categories(orgA) + "/" + categoryId + "/archive", "\"0\"");
    assertThat(inUse.status()).isEqualTo(409);
    assertThat(inUse.code()).isEqualTo("INGREDIENT_CATEGORY_IN_USE");
    post(owner, ingredients(orgA) + "/" + saltId + "/archive", "\"0\"");
    assertThat(post(owner, categories(orgA) + "/" + categoryId + "/archive", "\"0\"").field("status")).isEqualTo("ARCHIVED");
    assertThat(createIngredient(owner, orgA, body("Páprica", null, categoryId, "MASS", "G"), key()).code())
        .isEqualTo("INGREDIENT_CATEGORY_ARCHIVED");
    assertThat(post(owner, ingredients(orgA) + "/" + saltId + "/reactivate", "\"1\"").code()).isEqualTo("INGREDIENT_CATEGORY_ARCHIVED");
    assertThat(get(owner, ingredients(orgA) + "/" + saltId).field("status")).isEqualTo("ARCHIVED");
    assertThat(post(owner, categories(orgA) + "/" + categoryId + "/reactivate", "\"1\"").field("status")).isEqualTo("ACTIVE");
    assertThat(post(owner, ingredients(orgA) + "/" + saltId + "/reactivate", "\"1\"").field("status")).isEqualTo("ACTIVE");

    // Categoria de produto (Catalog) não é categoria de ingrediente.
    Response productCategory = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + orgA + "/categories", owner,
        Map.of("name", "Categoria de produto"), Map.of("Idempotency-Key", key()));
    assertThat(productCategory.status()).isEqualTo(201);
    assertThat(createIngredient(owner, orgA, body("Orégano", null, productCategory.field("id"), "MASS", "G"), key()).code())
        .isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");
    assertThat(get(owner, categories(orgA) + "/" + productCategory.field("id")).code()).isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");

    Response renamed = patch(owner, categories(orgA) + "/" + categoryId, "\"2\"", Map.of("name", "Especiarias"));
    assertThat(renamed.field("name")).isEqualTo("Especiarias");
    assertThat(get(owner, ingredients(orgA) + "/" + saltId).field("categoryName")).isEqualTo("Especiarias");
  }

  // ---------------------------------------------------------------- idempotência e concorrência

  @Test
  void idempotencyReplaysRejectsMismatchAndRevalidatesAuthorization() {
    String key = key();
    Response first = createIngredient(owner, orgA, body("Azeite extravirgem", "AZT-1", null, "VOLUME", "L"), key);
    Response replay = createIngredient(owner, orgA, body(" Azeite  extravirgem ", "azt-1", null, "VOLUME", "L"), key);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.field("id")).isEqualTo(first.field("id"));
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    Response mismatch = createIngredient(owner, orgA, body("Azeite extravirgem", "AZT-1", null, "VOLUME", "ML"), key);
    assertThat(mismatch.status()).isEqualTo(409);
    assertThat(mismatch.code()).isEqualTo("IDEMPOTENCY_CONFLICT");
    assertThat(createIngredient(owner, orgA, body("Sem chave", null, null, "MASS", "G"), null).code()).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");
    assertThat(createIngredient(owner, orgA, body("Curta", null, null, "MASS", "G"), "short").code()).isEqualTo("IDEMPOTENCY_KEY_REQUIRED");

    IngredientTestSupport.suspend(subjectOf(owner));
    Response suspended = createIngredient(owner, orgA, body("Azeite extravirgem", "AZT-1", null, "VOLUME", "L"), key);
    assertThat(suspended.status()).isEqualTo(403);
    assertThat(suspended.body()).doesNotContain(first.field("id"));
    IngredientTestSupport.reinstate(subjectOf(owner));

    Response otherTenant = createIngredient(ownerB, orgB, body("Azeite extravirgem", "AZT-1", null, "VOLUME", "L"), key);
    assertThat(otherTenant.status()).isEqualTo(201);
    assertThat(otherTenant.field("id")).isNotEqualTo(first.field("id"));
    assertThat(otherTenant.headers().getFirst("Idempotent-Replayed")).isNull();

    String categoryKey = key();
    Response category = createCategory(owner, orgA, "Óleos", categoryKey);
    assertThat(createCategory(owner, orgA, "Óleos", categoryKey).headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(createCategory(owner, orgA, "Gorduras", categoryKey).code()).isEqualTo("IDEMPOTENCY_CONFLICT");
    assertThat(category.status()).isEqualTo(201);
  }

  @Test
  void failedCreationDoesNotRecordSuccessAndRollsBackTheClaim() {
    createIngredient(owner, orgA, body("Fermento", "FRM-1", null, "MASS", "G"), key());
    String key = key();
    Response conflict = createIngredient(owner, orgA, body("Fermento seco", "FRM-1", null, "MASS", "G"), key);
    assertThat(conflict.code()).isEqualTo("INGREDIENT_CODE_CONFLICT");
    Integer claims = asTenant(orgA, IngredientTestSupport.profileOf(subjectOf(owner)), "ingredients.read", () -> jdbc.queryForObject(
        "select count(*) from operations.ingredient_idempotency where idempotency_key = ?", Integer.class, key));
    assertThat(claims).isZero();
    Integer audits = asTenant(orgA, UUID.randomUUID(), "ingredients.read", () -> jdbc.queryForObject(
        "select count(*) from operations.ingredient_audit where action = 'INGREDIENT_CREATED' and correlation_id = ?",
        Integer.class, conflict.headers().getFirst("X-Correlation-Id")));
    assertThat(audits).isZero();
    assertThat(conflict.body()).doesNotContainIgnoringCase("insert").doesNotContainIgnoringCase("constraint");
    assertThat(createIngredient(owner, orgA, body("Fermento seco", "FRM-2", null, "MASS", "G"), key).status()).isEqualTo(201);
  }

  @Test
  void concurrentRequestsWithTheSameKeyCreateExactlyOneIngredient() throws Exception {
    String key = key();
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      calls.add(() -> createIngredient(owner, orgA, body("Açúcar refinado", "ACR-1", null, "MASS", "KG"), key));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).allSatisfy(response -> assertThat(response.status()).as(response.body()).isEqualTo(201));
    assertThat(responses).extracting(response -> response.field("id")).containsOnly(responses.get(0).field("id"));
    assertThat(list(owner, ingredients(orgA) + "?search=ACR-1").json().get("totalElements")).isEqualTo(1);
  }

  @Test
  void concurrentUpdatesNeverOverwriteSilently() throws Exception {
    String id = createIngredient(owner, orgA, body("Canela", null, null, "MASS", "G"), key()).field("id");
    List<Callable<Response>> calls = new ArrayList<>();
    for (int i = 0; i < 4; i++) {
      String name = "Canela " + i;
      calls.add(() -> patch(owner, ingredients(orgA) + "/" + id, "\"0\"", Map.of("name", name)));
    }
    List<Response> responses = parallel(calls);
    assertThat(responses).filteredOn(response -> response.status() == 200).hasSize(1);
    assertThat(responses).filteredOn(response -> response.status() == 412).hasSize(3);
    assertThat(get(owner, ingredients(orgA) + "/" + id).field("version")).isEqualTo("1");
  }

  // ---------------------------------------------------------------- autorização e isolamento

  @Test
  void roleMatrixIsEnforcedByTheServer() {
    String categoryId = createCategory(owner, orgA, "Carnes", key()).field("id");
    String id = createIngredient(owner, orgA, body("Picanha", null, categoryId, "MASS", "KG"), key()).field("id");

    assertThat(list(manager, ingredients(orgA) + "?unitId=" + unitA1).items()).extracting(item -> item.get("id")).contains(id);
    assertThat(get(manager, ingredients(orgA) + "/summary?unitId=" + unitA1).status()).isEqualTo(200);
    assertThat(get(manager, categories(orgA) + "?unitId=" + unitA1).status()).isEqualTo(200);
    assertThat(get(manager, ingredients(orgA)).code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    assertThat(get(manager, ingredients(orgA) + "?unitId=" + unitA2).code()).isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    Response managerWrite = call(client(), HttpMethod.POST, ingredients(orgA) + "?unitId=" + unitA1, manager,
        body("Tentativa", null, null, "MASS", "G"), Map.of("Idempotency-Key", key()));
    assertThat(managerWrite.status()).isEqualTo(403);
    assertThat(managerWrite.code()).isEqualTo("ACCESS_DENIED");
    assertThat(call(client(), HttpMethod.PATCH, ingredients(orgA) + "/" + id + "?unitId=" + unitA1, manager,
        Map.of("name", "Alterado"), Map.of("If-Match", "\"0\"")).status()).isEqualTo(403);
    assertThat(call(client(), HttpMethod.POST, ingredients(orgA) + "/" + id + "/archive?unitId=" + unitA1, manager, null,
        Map.of("If-Match", "\"0\"")).status()).isEqualTo(403);
    assertThat(call(client(), HttpMethod.POST, categories(orgA) + "?unitId=" + unitA1, manager, Map.of("name", "Gestor"),
        Map.of("Idempotency-Key", key())).status()).isEqualTo(403);
    assertThat(get(cashier, ingredients(orgA) + "?unitId=" + unitA1).status()).isEqualTo(403);
    assertThat(get(kitchen, ingredients(orgA) + "?unitId=" + unitA2).status()).isEqualTo(403);
    assertThat(get(kitchen, categories(orgA) + "?unitId=" + unitA2).status()).isEqualTo(403);
    assertThat(call(client(), HttpMethod.POST, ingredients(orgA) + "?unitId=" + unitA1, cashier,
        body("Caixa", null, null, "MASS", "G"), Map.of("Idempotency-Key", key())).status()).isEqualTo(403);

    IngredientTestSupport.suspend(subjectOf(manager));
    assertThat(get(manager, ingredients(orgA) + "?unitId=" + unitA1).status()).isEqualTo(403);
    IngredientTestSupport.reinstate(subjectOf(manager));
    assertThat(get(manager, ingredients(orgA) + "?unitId=" + unitA1).status()).isEqualTo(200);

    assertThat(get(owner, ingredients(orgA) + "/" + id).field("version")).as("ninguém além do proprietário alterou").isEqualTo("0");
    assertThat(IngredientTestSupport.REQUESTED).containsOnly("ingredients.read", "ingredients.manage");
  }

  @Test
  void tenantsNeverSeeOrTouchEachOthersIngredients() {
    String categoryA = createCategory(owner, orgA, "Exclusiva A", key()).field("id");
    String ingredientA = createIngredient(owner, orgA, body("Ingrediente A", "ISO-A", categoryA, "MASS", "G"), key()).field("id");

    assertThat(get(ownerB, ingredients(orgA)).status()).isEqualTo(403);
    assertThat(get(ownerB, ingredients(orgB) + "/" + ingredientA).code()).isEqualTo("INGREDIENT_NOT_FOUND");
    assertThat(get(ownerB, categories(orgB) + "/" + categoryA).code()).isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");
    assertThat(list(ownerB, ingredients(orgB) + "?status=ALL&search=ISO-A").json().get("totalElements")).isEqualTo(0);
    assertThat(createIngredient(ownerB, orgB, body("Invasor", null, categoryA, "MASS", "G"), key()).code())
        .isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");
    String ingredientB = createIngredient(ownerB, orgB, body("Ingrediente B", null, null, "MASS", "G"), key()).field("id");
    assertThat(patch(ownerB, ingredients(orgB) + "/" + ingredientB, "\"0\"", Map.of("categoryId", categoryA)).code())
        .isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");
    assertThat(patch(ownerB, ingredients(orgB) + "/" + ingredientA, "\"0\"", Map.of("name", "Invadido")).code())
        .isEqualTo("INGREDIENT_NOT_FOUND");
    assertThat(post(ownerB, ingredients(orgB) + "/" + ingredientA + "/archive", "\"0\"").code()).isEqualTo("INGREDIENT_NOT_FOUND");
    assertThat(post(ownerB, categories(orgB) + "/" + categoryA + "/archive", "\"0\"").code()).isEqualTo("INGREDIENT_CATEGORY_NOT_FOUND");
    assertThat(get(ownerB, ingredients(orgB) + "/summary").json().get("totalIngredients")).isEqualTo(1);
    assertThat(get(owner, ingredients(orgA) + "/" + ingredientA).field("name")).isEqualTo("Ingrediente A");
    assertThat(get(owner, ingredients(orgA) + "/" + ingredientA).field("version")).isEqualTo("0");
  }

  @Test
  void massAssignmentMalformedInputAndTokensAreRejected() {
    Map<String, Object> forged = new HashMap<>(body("Forjado", null, null, "MASS", "G"));
    forged.put("organizationId", orgB.toString());
    Response massAssignment = call(client(), HttpMethod.POST, ingredients(orgA), owner, forged, Map.of("Idempotency-Key", key()));
    assertThat(massAssignment.status()).isEqualTo(400);
    assertThat(massAssignment.code()).isEqualTo("INGREDIENT_VALIDATION_FAILED");
    for (String field : List.of("stock", "cost", "supplier", "status")) {
      Map<String, Object> extra = new HashMap<>(body("Extra " + field, null, null, "MASS", "G"));
      extra.put(field, "x");
      assertThat(call(client(), HttpMethod.POST, ingredients(orgA), owner, extra, Map.of("Idempotency-Key", key())).status())
          .as(field).isEqualTo(400);
    }
    String id = createIngredient(owner, orgA, body("Legítimo", null, null, "MASS", "G"), key()).field("id");
    for (String field : List.of("status", "version", "id", "organizationId", "createdAt", "measurementDimension")) {
      assertThat(patch(owner, ingredients(orgA) + "/" + id, "\"0\"", Map.of(field, "x")).status()).as(field).isEqualTo(400);
    }
    Map<String, Object> nullName = new HashMap<>();
    nullName.put("name", null);
    assertThat(patch(owner, ingredients(orgA) + "/" + id, "\"0\"", nullName).status()).isEqualTo(400);
    assertThat(call(client(), HttpMethod.POST, ingredients(orgA), owner, "{not json", Map.of("Idempotency-Key", key())).code())
        .isEqualTo("MALFORMED_REQUEST");
    Map<String, Object> numeric = new HashMap<>(body("Numérico", null, null, "MASS", "G"));
    numeric.put("name", 42);
    assertThat(call(client(), HttpMethod.POST, ingredients(orgA), owner, numeric, Map.of("Idempotency-Key", key())).status()).isEqualTo(400);
    assertThat(get(owner, ingredients(orgA) + "/" + id).field("version")).isEqualTo("0");
    assertThat(get(owner, ingredients(orgA) + "/not-a-uuid").code()).isEqualTo("INGREDIENT_NOT_FOUND");
    assertThat(get(owner, "/api/v1/operations/organizations/not-a-uuid/ingredients").code()).isEqualTo("TENANT_CONTEXT_INVALID");

    String wrongAudience = OperationsTestJwtConfiguration.token("x", List.of("brasea-identity"), Instant.now().plusSeconds(60));
    assertThat(get(wrongAudience, ingredients(orgA)).status()).isEqualTo(401);
    assertThat(get(null, ingredients(orgA)).status()).isEqualTo(401);
    Response forgedHeaders = call(client(), HttpMethod.GET, ingredients(orgB), owner, null,
        Map.of("X-Organization-Id", orgB.toString(), "Brasea-Actor-Token", ownerB, "X-User-Id", "forged"));
    assertThat(forgedHeaders.status()).isEqualTo(403);
  }

  @Test
  void identityUnavailableFailsClosedWithoutWriting() {
    IngredientTestSupport.identityDown = true;
    Response down = createIngredient(owner, orgA, body("Sem identity", "IDN-1", null, "MASS", "G"), key());
    assertThat(down.status()).isEqualTo(503);
    assertThat(down.code()).isEqualTo("IDENTITY_UNAVAILABLE");
    assertThat(get(owner, ingredients(orgA)).status()).isEqualTo(503);
    assertThat(createCategory(owner, orgA, "Sem identity", key()).status()).isEqualTo(503);
    IngredientTestSupport.identityDown = false;
    assertThat(list(owner, ingredients(orgA) + "?status=ALL&search=IDN-1").json().get("totalElements")).isEqualTo(0);
    assertThat(list(owner, categories(orgA) + "?status=ALL").json().get("totalElements")).isEqualTo(0);
  }

  // ---------------------------------------------------------------- RLS direto com operations_app

  @Test
  void rlsIsolatesRealIngredientTablesForTheRuntimeRole() throws Exception {
    String categoryA = createCategory(owner, orgA, "RLS A", key()).field("id");
    createIngredient(owner, orgA, body("RLS ingrediente", "RLS-1", categoryA, "MASS", "G"), key());
    String categoryB = createCategory(ownerB, orgB, "RLS B", key()).field("id");
    UUID profile = UUID.randomUUID();

    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      assertThat(count(app, "select count(*) from operations.ingredients")).isZero();
      assertThat(count(app, "select count(*) from operations.ingredient_categories")).isZero();
      assertThat(failsWith(app, insertCategory(orgA, "Sem contexto"))).isEqualTo("42501");
      app.rollback();

      bind(app, orgA, profile, "ingredients.read");
      assertThat(count(app, "select count(*) from operations.ingredients where organization_id = '" + orgB + "'")).isZero();
      assertThat(count(app, "select count(*) from operations.ingredients")).isPositive();
      assertThat(failsWith(app, insertCategory(orgA, "Leitura"))).isEqualTo("42501");
      app.rollback();

      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, insertCategory(orgA, "Permissão do catálogo"))).as("catalog.manage não grava ingredientes")
          .isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "catalog.manage");
      assertThat(failsWith(app, insertIngredient(orgA, null, "Catálogo", "CAT-1"))).isEqualTo("42501");
      app.rollback();

      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, insertCategory(orgB, "Outro tenant"))).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, "update operations.ingredients set organization_id = '" + orgB + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, "update operations.ingredients set measurement_dimension = 'VOLUME'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, "update operations.ingredients set base_unit = 'L'")).as("unidade de outra dimensão").isEqualTo("23514");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, "delete from operations.ingredients")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, insertIngredient(orgA, categoryB, "Cruzado", "CRZ-1"))).isIn("23503", "P0001");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      assertThat(failsWith(app, "update operations.ingredient_audit set action = 'INGREDIENT_CREATED'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, profile, "ingredients.manage");
      try (var statement = app.createStatement()) {
        assertThat(statement.executeUpdate("update operations.ingredients set name = name where organization_id = '" + orgB + "'"))
            .isZero();
      }
      app.commit();

      assertThat(count(app, "select count(*) from operations.ingredients")).as("after commit").isZero();
      try (var statement = app.createStatement()) {
        statement.execute("select set_config('brasea.organization_id', 'not-a-uuid', true)");
        assertThat(failsWith(app, "select count(*) from operations.ingredients")).isEqualTo("22P02");
      }
      app.rollback();
      assertThat(count(app, "select count(*) from operations.ingredients")).as("after rollback").isZero();
      app.rollback();
    }
  }

  @Test
  void databaseClosesTheRaceBetweenArchivingACategoryAndAssigningAnIngredient() throws Exception {
    String categoryId = createCategory(owner, orgA, "Corrida", key()).field("id");
    UUID profile = UUID.randomUUID();
    try (Connection writer = runtime(); Connection archiver = runtime()) {
      writer.setAutoCommit(false);
      archiver.setAutoCommit(false);
      bind(writer, orgA, profile, "ingredients.manage");
      bind(archiver, orgA, profile, "ingredients.manage");
      try (var statement = writer.createStatement()) {
        statement.executeUpdate(insertIngredient(orgA, categoryId, "Concorrente", "RACE-1"));
      }
      ExecutorService executor = Executors.newSingleThreadExecutor();
      Future<String> archive = executor.submit(() -> failsWith(archiver,
          "update operations.ingredient_categories set status = 'ARCHIVED', version = version + 1 where id = '" + categoryId + "'"));
      Thread.sleep(500);
      assertThat(archive.isDone()).as("archive must wait for the ingredient transaction").isFalse();
      writer.commit();
      assertThat(archive.get(10, TimeUnit.SECONDS)).isEqualTo("P0001");
      archiver.rollback();
      executor.shutdownNow();
    }
    try (Connection archiver = runtime(); Connection writer = runtime()) {
      archiver.setAutoCommit(false);
      writer.setAutoCommit(false);
      String emptyId = createCategory(owner, orgA, "Corrida inversa", key()).field("id");
      bind(archiver, orgA, profile, "ingredients.manage");
      bind(writer, orgA, profile, "ingredients.manage");
      try (var statement = archiver.createStatement()) {
        assertThat(statement.executeUpdate(
            "update operations.ingredient_categories set status = 'ARCHIVED', version = version + 1 where id = '" + emptyId + "'"))
            .isEqualTo(1);
      }
      ExecutorService executor = Executors.newSingleThreadExecutor();
      Future<String> insert = executor.submit(() -> failsWith(writer, insertIngredient(orgA, emptyId, "Atrasado", "RACE-2")));
      Thread.sleep(500);
      assertThat(insert.isDone()).isFalse();
      archiver.commit();
      assertThat(insert.get(10, TimeUnit.SECONDS)).isEqualTo("P0001");
      writer.rollback();
      executor.shutdownNow();
    }
    // Pela API: a categoria com ingrediente ativo continua ativa e o arquivamento é recusado.
    assertThat(post(owner, categories(orgA) + "/" + categoryId + "/archive", "\"0\"").code()).isEqualTo("INGREDIENT_CATEGORY_IN_USE");
  }

  // ---------------------------------------------------------------- utilidades

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private static String ingredients(UUID organization) {
    return "/api/v1/operations/organizations/" + organization + "/ingredients";
  }

  private static String categories(UUID organization) {
    return "/api/v1/operations/organizations/" + organization + "/ingredient-categories";
  }

  private static String key() {
    return "test-" + UUID.randomUUID().toString().replace("-", "");
  }

  private static Map<String, Object> body(String name, String code, String categoryId, String dimension, String unit) {
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    if (code != null) {
      body.put("code", code);
    }
    if (categoryId != null) {
      body.put("categoryId", categoryId);
    }
    body.put("measurementDimension", dimension);
    body.put("baseUnit", unit);
    return body;
  }

  private static String insertCategory(UUID organization, String name) {
    return "insert into operations.ingredient_categories values (gen_random_uuid(), '" + organization + "', '" + name + "', '"
        + name.toLowerCase() + "', null, 'ACTIVE', now(), now(), 0)";
  }

  private static String insertIngredient(UUID organization, String categoryId, String name, String code) {
    return "insert into operations.ingredients values (gen_random_uuid(), '" + organization + "', "
        + (categoryId == null ? "null" : "'" + categoryId + "'") + ", '" + name + "', '" + name.toLowerCase() + "', null, '"
        + code + "', 'MASS', 'G', 'ACTIVE', now(), now(), 0)";
  }

  private Response createCategory(String token, UUID organization, String name, String key) {
    return call(client(), HttpMethod.POST, categories(organization), token, Map.of("name", name), Map.of("Idempotency-Key", key));
  }

  private Response createIngredient(String token, UUID organization, Map<String, Object> body, String key) {
    Map<String, String> headers = key == null ? Map.of() : Map.of("Idempotency-Key", key);
    return call(client(), HttpMethod.POST, ingredients(organization), token, body, headers);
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
