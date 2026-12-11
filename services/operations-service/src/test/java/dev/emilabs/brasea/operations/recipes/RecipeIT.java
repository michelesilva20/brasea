package dev.emilabs.brasea.operations.recipes;

import static dev.emilabs.brasea.operations.recipes.RecipeTestSupport.Role.CASHIER;
import static dev.emilabs.brasea.operations.recipes.RecipeTestSupport.Role.KITCHEN;
import static dev.emilabs.brasea.operations.recipes.RecipeTestSupport.Role.MANAGER;
import static dev.emilabs.brasea.operations.recipes.RecipeTestSupport.Role.OWNER;
import static dev.emilabs.brasea.operations.recipes.RecipeTestSupport.call;
import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.operations.recipes.RecipeTestSupport.Response;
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
 * Fichas técnicas reais sobre PostgreSQL 18.7 (Testcontainers). A aplicação usa operations_app
 * (sem SUPERUSER e sem BYPASSRLS); o Flyway usa operations_migrator.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class RecipeIT {

  private static final String MIGRATOR_PASSWORD = "migrator-secret";
  private static final String APP_PASSWORD = "app-secret";
  private static final List<String> TABLES = List.of("recipes", "recipe_draft_items", "recipe_draft_steps",
      "recipe_versions", "recipe_version_items", "recipe_version_steps", "recipe_audit", "recipe_idempotency");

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
    RecipeTestSupport.bindDecider(tokens, Map.of(orgA, Set.of(unitA1, unitA2), orgB, Set.of(unitB1)));
  }

  private String issue(String subject, UUID organization, RecipeTestSupport.Role role, Set<UUID> units) {
    String token = RecipeTestSupport.member(subject, organization, role, units);
    tokens.put(subject, token);
    return token;
  }

  // ---------------------------------------------------------------- migração e privilégios

  @Test
  void migrationV5IsAppliedWithForcedRlsAndImmutablePublishedVersions() throws Exception {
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
        assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', 'TRUNCATE')"))
            .as(table + " TRUNCATE").isFalse();
      }
      for (String table : List.of("recipes", "recipe_versions", "recipe_version_items", "recipe_version_steps",
          "recipe_audit", "recipe_idempotency")) {
        assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', 'DELETE')"))
            .as(table + " DELETE").isFalse();
      }
      for (String table : List.of("recipe_versions", "recipe_version_items", "recipe_version_steps", "recipe_audit",
          "recipe_draft_items", "recipe_draft_steps")) {
        assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations." + table + "', 'UPDATE')"))
            .as(table + " UPDATE").isFalse();
      }
      for (String column : List.of("id", "organization_id", "created_at")) {
        assertThat(bool(statement,
            "select has_column_privilege('operations_app', 'operations.recipes', '" + column + "', 'UPDATE')"))
            .as("recipes." + column).isFalse();
      }
      assertThat(bool(statement, "select has_table_privilege('operations_app', 'operations.recipe_draft_items', 'DELETE')"))
          .isTrue();
    }
  }

  @Test
  void v5UpgradesAnExistingV4DatabaseAndKeepsProductsAndIngredients() throws Exception {
    String database = "upgrade_" + UUID.randomUUID().toString().replace("-", "").substring(0, 8);
    try (var connection = admin(); var statement = connection.createStatement()) {
      statement.execute("create database " + database);
      statement.execute("grant connect, create on database " + database + " to operations_migrator");
      statement.execute("grant connect on database " + database + " to operations_app");
    }
    String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + database);
    var base = Flyway.configure().dataSource(url, "operations_migrator", MIGRATOR_PASSWORD)
        .schemas("operations").defaultSchema("operations").createSchemas(true).locations("classpath:db/migration");
    assertThat(base.target("4").load().migrate().migrationsExecuted).isEqualTo(4);
    UUID organization = UUID.randomUUID();
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), null, "ingredients.manage");
      try (var statement = app.createStatement()) {
        statement.executeUpdate("insert into operations.ingredients (id, organization_id, name, name_key, measurement_dimension,"
            + " base_unit, status, created_at, updated_at, version) values (gen_random_uuid(), '" + organization
            + "', 'Antes da V5', 'antes da v5', 'MASS', 'KG', 'ACTIVE', now(), now(), 0)");
      }
      app.commit();
    }
    var upgrade = base.target("5").load().migrate();
    assertThat(upgrade.migrationsExecuted).isEqualTo(1);
    assertThat(upgrade.targetSchemaVersion).isEqualTo("5");
    try (Connection app = DriverManager.getConnection(url, "operations_app", APP_PASSWORD)) {
      app.setAutoCommit(false);
      bind(app, organization, UUID.randomUUID(), null, "recipes.read");
      assertThat(count(app, "select count(*) from operations.ingredients")).isEqualTo(1);
      assertThat(count(app, "select count(*) from operations.recipes")).isZero();
      app.rollback();
    }
  }

  // ---------------------------------------------------------------- ciclo completo pela API

  @Test
  void ownerCreatesDraftsPublishesAndKeepsAnImmutableHistory() throws Exception {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String milk = ingredient(owner, orgA, "Leite", "VOLUME", "L");
    String egg = ingredient(owner, orgA, "Ovo", "COUNT", "UNIT");
    String product = product(owner, orgA, "Bolo de fubá", "BOLO-1");

    Response created = create(owner, orgA, recipeBody("  Bolo   de fubá ", "Receita da casa", product), key());
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    assertThat(created.headers().getETag()).isEqualTo("\"0\"");
    assertThat(created.headers().getCacheControl()).contains("no-store");
    assertThat(created.field("name")).isEqualTo("Bolo de fubá");
    assertThat(created.field("productId")).isEqualTo(product);
    assertThat(created.field("productName")).isEqualTo("Bolo de fubá");
    assertThat(created.field("status")).isEqualTo("ACTIVE");
    assertThat(created.json().get("currentVersion")).isNull();
    assertThat(created.json().get("hasUnpublishedChanges")).isEqualTo(false);
    String recipe = created.field("id");

    expect(publish(owner, orgA, recipe, "0", key()), 409, "RECIPE_EMPTY");

    Response saved = draft(owner, orgA, recipe, "0", content(yieldOf("12", "PORTION"),
        List.of(item(flour, "0.5", "KG"), item(milk, "300", "ML"), item(egg, "4", "UNIT")),
        List.of("Misture os secos", "Adicione o leite e os ovos", "Asse por 40 minutos"), "Forno a 180 °C"));
    assertThat(saved.status()).as(saved.body()).isEqualTo(200);
    assertThat(saved.headers().getETag()).isEqualTo("\"1\"");
    assertThat(saved.json().get("hasUnpublishedChanges")).isEqualTo(true);
    Map<String, Object> draftBody = map(saved.json().get("draft"));
    assertThat(map(draftBody.get("yield"))).containsEntry("quantity", "12").containsEntry("unit", "PORTION");
    List<Map<String, Object>> items = list(draftBody.get("items"));
    assertThat(items).extracting(item -> item.get("ingredientName")).containsExactly("Farinha", "Leite", "Ovo");
    assertThat(items.get(0)).containsEntry("quantity", "0.5").containsEntry("unit", "KG")
        .containsEntry("canonicalQuantity", "500").containsEntry("canonicalUnit", "G")
        .containsEntry("ingredientStatus", "ACTIVE");
    assertThat(items.get(1)).containsEntry("canonicalQuantity", "300").containsEntry("canonicalUnit", "ML");
    assertThat(draftBody.get("steps")).isEqualTo(List.of("Misture os secos", "Adicione o leite e os ovos", "Asse por 40 minutos"));
    assertThat(draftBody.get("notes")).isEqualTo("Forno a 180 °C");

    // Mesmo conteúdo, com decimais equivalentes: nada muda.
    Response same = draft(owner, orgA, recipe, "1", content(yieldOf("12.0", "PORTION"),
        List.of(item(flour, "0.500", "KG"), item(milk, "300", "ML"), item(egg, "4", "UNIT")),
        List.of("Misture os secos", "Adicione o leite e os ovos", "Asse por 40 minutos"), "Forno a 180 °C"));
    assertThat(same.headers().getETag()).isEqualTo("\"1\"");

    String publishKey = key();
    Response v1 = publish(owner, orgA, recipe, "1", publishKey);
    assertThat(v1.status()).as(v1.body()).isEqualTo(201);
    assertThat(v1.field("number")).isEqualTo("1");
    assertThat(v1.json().get("current")).isEqualTo(true);
    assertThat(v1.headers().getETag()).isEqualTo("\"2\"");
    assertThat(v1.field("publishedByProfileId")).isEqualTo(RecipeTestSupport.profileOf(subjectOf(owner)).toString());
    assertThat(list(map(v1.json().get("content")).get("items"))).hasSize(3);
    Response replay = publish(owner, orgA, recipe, "1", publishKey);
    assertThat(replay.status()).isEqualTo(201);
    assertThat(replay.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(replay.field("number")).isEqualTo("1");
    expect(publish(owner, orgA, recipe, "2", publishKey), 409, "IDEMPOTENCY_CONFLICT");
    expect(publish(owner, orgA, recipe, "2", key()), 409, "RECIPE_UNCHANGED");

    Response changed = draft(owner, orgA, recipe, "2", content(yieldOf("2.4", "KG"),
        List.of(item(egg, "6", "UNIT"), item(flour, "750", "G")), List.of("Bata tudo"), null));
    assertThat(changed.status()).as(changed.body()).isEqualTo(200);
    assertThat(changed.json().get("currentVersion")).isEqualTo(1);
    Response v2 = publish(owner, orgA, recipe, "3", key());
    assertThat(v2.status()).as(v2.body()).isEqualTo(201);
    assertThat(v2.field("number")).isEqualTo("2");

    Response history = get(owner, orgA, null, "/recipes/" + recipe + "/versions");
    assertThat(history.items()).extracting(item -> item.get("number")).containsExactly(2, 1);
    assertThat(history.items()).extracting(item -> item.get("current")).containsExactly(true, false);
    assertThat(history.items().get(1)).containsEntry("itemCount", 3);
    Response first = get(owner, orgA, null, "/recipes/" + recipe + "/versions/1");
    assertThat(first.json().get("current")).isEqualTo(false);
    Map<String, Object> firstContent = map(first.json().get("content"));
    assertThat(map(firstContent.get("yield"))).containsEntry("quantity", "12").containsEntry("unit", "PORTION");
    assertThat(list(firstContent.get("items"))).extracting(item -> item.get("ingredientName"))
        .containsExactly("Farinha", "Leite", "Ovo");
    assertThat(firstContent.get("notes")).isEqualTo("Forno a 180 °C");
    expect(get(owner, orgA, null, "/recipes/" + recipe + "/versions/9"), 404, "RECIPE_VERSION_NOT_FOUND");
    expect(get(owner, orgA, null, "/recipes/" + recipe + "/versions/abc"), 404, "RECIPE_VERSION_NOT_FOUND");

    Response read = get(owner, orgA, null, "/recipes/" + recipe);
    assertThat(read.json().get("currentVersion")).isEqualTo(2);
    assertThat(read.json().get("hasUnpublishedChanges")).isEqualTo(false);
    assertThat(read.field("publishedAt")).isNotNull();

    assertThat(count("select count(*) from operations.recipe_audit where entity_id = '" + recipe + "'")).isEqualTo(5);
    assertThat(count("select count(*) from operations.recipe_audit where entity_id = '" + recipe
        + "' and action = 'RECIPE_VERSION_PUBLISHED' and version_number = 2")).isEqualTo(1);
    assertThat(count("select count(*) from operations.recipe_audit where entity_id = '" + recipe
        + "' and changed_fields::text like '%token%'")).isZero();
  }

  @Test
  void listSummaryAndFiltersCountRealRows() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String withRecipe = product(owner, orgA, "Pão francês", "PAO-1");
    product(owner, orgA, "Café coado", "CAFE-1");
    String linked = create(owner, orgA, recipeBody("Pão francês", null, withRecipe), key()).field("id");
    String base = create(owner, orgA, recipeBody("Massa base", null, null), key()).field("id");
    String archived = create(owner, orgA, recipeBody("Antiga", null, null), key()).field("id");
    assertThat(post(owner, orgA, "/recipes/" + archived + "/archive", "0").status()).isEqualTo(200);
    draft(owner, orgA, linked, "0", content(yieldOf("10", "PORTION"), List.of(item(flour, "1", "KG")), List.of(), null));
    publish(owner, orgA, linked, "1", key());
    draft(owner, orgA, base, "0", content(null, List.of(item(flour, "1", "KG")), List.of(), null));

    Response summary = get(owner, orgA, null, "/recipes/summary");
    assertThat(summary.json()).containsEntry("activeRecipes", 2).containsEntry("archivedRecipes", 1)
        .containsEntry("publishedRecipes", 1).containsEntry("activeWithoutProduct", 1)
        .containsEntry("activeProductsWithoutRecipe", 1).containsEntry("unpublishedChanges", 1);

    assertThat(get(owner, orgA, null, "/recipes").items()).extracting(item -> item.get("name"))
        .containsExactly("Massa base", "Pão francês");
    assertThat(get(owner, orgA, null, "/recipes?status=ALL&sort=name,desc").items()).extracting(item -> item.get("name"))
        .containsExactly("Pão francês", "Massa base", "Antiga");
    assertThat(get(owner, orgA, null, "/recipes?product=LINKED").items()).extracting(item -> item.get("id"))
        .containsExactly(linked);
    assertThat(get(owner, orgA, null, "/recipes?product=UNLINKED").items()).extracting(item -> item.get("id"))
        .containsExactly(base);
    assertThat(get(owner, orgA, null, "/recipes?productId=" + withRecipe).items()).extracting(item -> item.get("id"))
        .containsExactly(linked);
    assertThat(get(owner, orgA, null, "/recipes?search=FRANC").items()).extracting(item -> item.get("id"))
        .containsExactly(linked);
    assertThat(get(owner, orgA, null, "/recipes?search=50%25").items()).isEmpty();
    Response page = get(owner, orgA, null, "/recipes?size=1&page=1");
    assertThat(page.json()).containsEntry("totalElements", 2).containsEntry("totalPages", 2);
    assertThat(page.items().getFirst()).containsEntry("draftItemCount", 1);
    expect(get(owner, orgA, null, "/recipes?sort=cost"), 400, "INVALID_QUERY");
    expect(get(owner, orgA, null, "/recipes?product=MAYBE"), 400, "INVALID_QUERY");
    expect(get(owner, orgA, null, "/recipes?size=101"), 400, "INVALID_QUERY");
  }

  // ---------------------------------------------------------------- regras de produto e ingrediente

  @Test
  void aProductHasAtMostOneActiveRecipeAndArchivedProductsCannotBeLinked() {
    String product = product(owner, orgA, "Feijoada", "FEIJ-1");
    String first = create(owner, orgA, recipeBody("Feijoada", null, product), key()).field("id");
    expect(create(owner, orgA, recipeBody("Feijoada light", null, product), key()), 409, "PRODUCT_ALREADY_HAS_RECIPE");
    String second = create(owner, orgA, recipeBody("Feijoada light", null, null), key()).field("id");
    expect(patch(owner, orgA, second, "0", Map.of("productId", product)), 409, "PRODUCT_ALREADY_HAS_RECIPE");
    // Arquivar a primeira libera o produto; reativá-la depois esbarra na segunda.
    assertThat(post(owner, orgA, "/recipes/" + first + "/archive", "0").status()).isEqualTo(200);
    Response moved = patch(owner, orgA, second, "0", Map.of("productId", product));
    assertThat(moved.status()).as(moved.body()).isEqualTo(200);
    expect(post(owner, orgA, "/recipes/" + first + "/restore", "1"), 409, "PRODUCT_ALREADY_HAS_RECIPE");
    expect(patch(owner, orgA, first, "1", Map.of("name", "Outra")), 409, "RECIPE_ARCHIVED");

    String archivedProduct = product(owner, orgA, "Sopa de inverno", "SOPA-1");
    Response archivedNow = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + orgA + "/products/"
        + archivedProduct + "/archive", owner, null, Map.of("If-Match", "\"0\""));
    assertThat(archivedNow.status()).as(archivedNow.body()).isEqualTo(200);
    expect(create(owner, orgA, recipeBody("Sopa", null, archivedProduct), key()), 409, "PRODUCT_ARCHIVED");
    expect(create(owner, orgA, recipeBody("Sopa", null, UUID.randomUUID().toString()), key()), 404, "PRODUCT_NOT_FOUND");
    expect(create(owner, orgA, recipeBody("feijoada", null, null), key()), 409, "RECIPE_NAME_CONFLICT");
    Response unlinked = patch(owner, orgA, second, "1", nullable("productId", null));
    assertThat(unlinked.json().get("productId")).isNull();
  }

  @Test
  void archivedIngredientsStayInPublishedVersionsButBlockNewDraftsAndPublications() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String salt = ingredient(owner, orgA, "Sal", "MASS", "G");
    String recipe = create(owner, orgA, recipeBody("Pão", null, null), key()).field("id");
    draft(owner, orgA, recipe, "0", content(yieldOf("1", "KG"), List.of(item(flour, "1", "KG"), item(salt, "20", "G")),
        List.of(), null));
    assertThat(publish(owner, orgA, recipe, "1", key()).status()).isEqualTo(201);
    draft(owner, orgA, recipe, "2", content(yieldOf("1", "KG"), List.of(item(flour, "1", "KG"), item(salt, "25", "G")),
        List.of(), null));
    Response archived = call(client(), HttpMethod.POST,
        "/api/v1/operations/organizations/" + orgA + "/ingredients/" + salt + "/archive", owner, null, Map.of("If-Match", "\"0\""));
    assertThat(archived.status()).as(archived.body()).isEqualTo(200);

    expect(publish(owner, orgA, recipe, "3", key()), 409, "INGREDIENT_ARCHIVED");
    expect(draft(owner, orgA, recipe, "3", content(yieldOf("1", "KG"), List.of(item(salt, "30", "G")), List.of(), null)),
        409, "INGREDIENT_ARCHIVED");
    Response version = get(owner, orgA, null, "/recipes/" + recipe + "/versions/1");
    assertThat(list(map(version.json().get("content")).get("items"))).extracting(item -> item.get("ingredientStatus"))
        .containsExactly("ACTIVE", "ARCHIVED");
    Response read = get(owner, orgA, null, "/recipes/" + recipe);
    assertThat(list(map(read.json().get("draft")).get("items"))).extracting(item -> item.get("ingredientStatus"))
        .containsExactly("ACTIVE", "ARCHIVED");
    // Removido o ingrediente arquivado, o rascunho volta a publicar.
    assertThat(draft(owner, orgA, recipe, "3", content(yieldOf("1", "KG"), List.of(item(flour, "1", "KG")), List.of(), null))
        .status()).isEqualTo(200);
    assertThat(publish(owner, orgA, recipe, "4", key()).field("number")).isEqualTo("2");
  }

  @Test
  void draftValidationUsesStableCodes() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String egg = ingredient(owner, orgA, "Ovo", "COUNT", "UNIT");
    String recipe = create(owner, orgA, recipeBody("Validação", null, null), key()).field("id");
    expect(draft(owner, orgA, recipe, "0", content(null, List.of(item(flour, "1", "ML")), List.of(), null)), 400, "INCOMPATIBLE_UNIT");
    expect(draft(owner, orgA, recipe, "0", content(null, List.of(item(egg, "1.5", "UNIT")), List.of(), null)), 400, "INVALID_QUANTITY");
    expect(draft(owner, orgA, recipe, "0", content(null, List.of(item(flour, "0", "G")), List.of(), null)), 400, "INVALID_QUANTITY");
    expect(draft(owner, orgA, recipe, "0", content(null,
        List.of(item(flour, "1", "G"), item(flour, "2", "KG")), List.of(), null)), 400, "DUPLICATE_INGREDIENT");
    expect(draft(owner, orgA, recipe, "0", content(yieldOf("1.5", "PORTION"), List.of(), List.of(), null)), 400, "INVALID_QUANTITY");
    expect(draft(owner, orgA, recipe, "0", content(null,
        List.of(item(UUID.randomUUID().toString(), "1", "G")), List.of(), null)), 404, "INGREDIENT_NOT_FOUND");
    Map<String, Object> numeric = new HashMap<>(content(null, List.of(), List.of(), null));
    numeric.put("items", List.of(Map.of("ingredientId", flour, "quantity", 1.5, "unit", "KG")));
    expect(draft(owner, orgA, recipe, "0", numeric), 400, "INVALID_QUANTITY");
    Map<String, Object> extra = new HashMap<>(content(null, List.of(), List.of(), null));
    extra.put("cost", "10");
    expect(draft(owner, orgA, recipe, "0", extra), 400, "RECIPE_VALIDATION_FAILED");
    List<Map<String, Object>> tooMany = new ArrayList<>();
    for (int index = 0; index < 101; index++) {
      tooMany.add(item(flour, "1", "G"));
    }
    expect(draft(owner, orgA, recipe, "0", content(null, tooMany, List.of(), null)), 400, "RECIPE_VALIDATION_FAILED");
    // Nada foi gravado.
    assertThat(count("select count(*) from operations.recipe_draft_items where recipe_id = '" + recipe + "'")).isZero();
    assertThat(get(owner, orgA, null, "/recipes/" + recipe).headers().getETag()).isEqualTo("\"0\"");
  }

  @Test
  void ifMatchAndIdempotencyProtectWrites() {
    String recipe = create(owner, orgA, recipeBody("Concorrência", null, null), key()).field("id");
    expect(call(client(), HttpMethod.PATCH, recipes(orgA) + "/" + recipe, owner, Map.of("name", "Sem versão"), Map.of()),
        428, "VERSION_REQUIRED");
    expect(patch(owner, orgA, recipe, "7", Map.of("name", "Velha")), 412, "VERSION_CONFLICT");
    expect(draft(owner, orgA, recipe, "7", content(null, List.of(), List.of(), null)), 412, "VERSION_CONFLICT");
    expect(publish(owner, orgA, recipe, null, key()), 428, "VERSION_REQUIRED");
    expect(call(client(), HttpMethod.POST, recipes(orgA), owner, recipeBody("Sem chave", null, null), Map.of()),
        400, "IDEMPOTENCY_KEY_REQUIRED");

    String createKey = key();
    Response first = create(owner, orgA, recipeBody("Idempotente", null, null), createKey);
    Response again = create(owner, orgA, recipeBody(" idempotente ", null, null), createKey);
    assertThat(again.status()).isEqualTo(201);
    assertThat(again.headers().getFirst("Idempotent-Replayed")).isEqualTo("true");
    assertThat(again.field("id")).isEqualTo(first.field("id"));
    expect(create(owner, orgA, recipeBody("Outra", null, null), createKey), 409, "IDEMPOTENCY_CONFLICT");
    assertThat(count("select count(*) from operations.recipes where organization_id = '" + orgA + "'")).isEqualTo(2);
  }

  // ---------------------------------------------------------------- autorização e isolamento

  @Test
  void managerAndKitchenReadWhileOnlyTheOwnerManages() {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String recipe = create(owner, orgA, recipeBody("Pizza", null, null), key()).field("id");
    draft(owner, orgA, recipe, "0", content(yieldOf("8", "PORTION"), List.of(item(flour, "1", "KG")), List.of("Abra a massa"), null));
    publish(owner, orgA, recipe, "1", key());

    for (String reader : List.of(manager, kitchen)) {
      assertThat(get(reader, orgA, unitA1, "/recipes").items()).hasSize(1);
      assertThat(get(reader, orgA, unitA1, "/recipes/" + recipe).status()).isEqualTo(200);
      assertThat(get(reader, orgA, unitA1, "/recipes/" + recipe + "/versions/1").status()).isEqualTo(200);
      assertThat(get(reader, orgA, unitA1, "/recipes/summary").status()).isEqualTo(200);
      expect(get(reader, orgA, unitA2, "/recipes"), 403, "BUSINESS_UNIT_NOT_AUTHORIZED");
      expect(call(client(), HttpMethod.POST, recipes(orgA) + "?unitId=" + unitA1, reader, recipeBody("Nova", null, null),
          Map.of("Idempotency-Key", key())), 403, "ACCESS_DENIED");
      expect(call(client(), HttpMethod.PUT, recipes(orgA) + "/" + recipe + "/draft?unitId=" + unitA1, reader,
          content(null, List.of(), List.of(), null), Map.of("If-Match", "\"2\"")), 403, "ACCESS_DENIED");
      expect(call(client(), HttpMethod.POST, recipes(orgA) + "/" + recipe + "/archive?unitId=" + unitA1, reader, null,
          Map.of("If-Match", "\"2\"")), 403, "ACCESS_DENIED");
    }
    expect(get(cashier, orgA, unitA1, "/recipes"), 403, "ACCESS_DENIED");
    // A cozinha não ganha ingredientes nem catálogo por ler receitas.
    expect(call(client(), HttpMethod.GET, "/api/v1/operations/organizations/" + orgA + "/ingredients?unitId=" + unitA1,
        kitchen, null, Map.of()), 403, "ACCESS_DENIED");
    assertThat(RecipeTestSupport.REQUESTED).contains("recipes.read", "recipes.manage");
    assertThat(get(owner, orgA, null, "/recipes/" + recipe).headers().getETag()).isEqualTo("\"2\"");
  }

  @Test
  void organizationsAreIsolated() {
    String productB = product(ownerB, orgB, "Produto B", "PRD-B");
    String ingredientB = ingredient(ownerB, orgB, "Ingrediente B", "MASS", "G");
    String recipeB = create(ownerB, orgB, recipeBody("Receita B", null, productB), key()).field("id");
    String recipeA = create(owner, orgA, recipeBody("Receita B", null, null), key()).field("id");

    expect(get(owner, orgA, null, "/recipes/" + recipeB), 404, "RECIPE_NOT_FOUND");
    expect(get(owner, orgB, null, "/recipes"), 403, "ACCESS_DENIED");
    expect(create(owner, orgA, recipeBody("Com produto alheio", null, productB), key()), 404, "PRODUCT_NOT_FOUND");
    expect(draft(owner, orgA, recipeA, "0", content(null, List.of(item(ingredientB, "1", "G")), List.of(), null)),
        404, "INGREDIENT_NOT_FOUND");
    assertThat(get(owner, orgA, null, "/recipes").items()).extracting(item -> item.get("id")).containsExactly(recipeA);
    expect(get(owner, orgA, null, "/recipes/not-a-uuid"), 404, "RECIPE_NOT_FOUND");
    expect(get(owner, orgA, null, "/recipes/" + recipeB + "/versions"), 404, "RECIPE_NOT_FOUND");
  }

  @Test
  void identityOutageFailsClosedWithoutWriting() {
    RecipeTestSupport.identityDown = true;
    expect(create(owner, orgA, recipeBody("Fora do ar", null, null), key()), 503, "IDENTITY_UNAVAILABLE");
    expect(get(owner, orgA, null, "/recipes"), 503, "IDENTITY_UNAVAILABLE");
    RecipeTestSupport.identityDown = false;
    assertThat(count("select count(*) from operations.recipes where organization_id = '" + orgA + "'")).isZero();
    assertThat(count("select count(*) from operations.recipe_idempotency where organization_id = '" + orgA + "'")).isZero();
  }

  @Test
  void rlsBlocksWritesWithoutRecipesManageAndPublishedVersionsCannotBeRewritten() throws Exception {
    String flour = ingredient(owner, orgA, "Farinha", "MASS", "KG");
    String recipe = create(owner, orgA, recipeBody("Imutável", null, null), key()).field("id");
    draft(owner, orgA, recipe, "0", content(yieldOf("1", "KG"), List.of(item(flour, "1", "KG")), List.of("Passo"), null));
    publish(owner, orgA, recipe, "1", key());
    try (Connection app = runtime()) {
      app.setAutoCommit(false);
      assertThat(count(app, "select count(*) from operations.recipes")).isZero();
      assertThat(count(app, "select count(*) from operations.recipe_versions")).isZero();
      app.rollback();
      bind(app, orgB, UUID.randomUUID(), null, "recipes.manage");
      assertThat(count(app, "select count(*) from operations.recipe_version_items")).isZero();
      app.rollback();
      UUID actor = UUID.randomUUID();
      bind(app, orgA, actor, null, "recipes.manage");
      assertThat(count(app, "select count(*) from operations.recipe_version_items")).isEqualTo(1);
      assertThat(failsWith(app, "update operations.recipe_version_items set quantity = 2 where recipe_id = '" + recipe + "'"))
          .isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, null, "recipes.manage");
      assertThat(failsWith(app, "delete from operations.recipe_versions where recipe_id = '" + recipe + "'")).isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, null, "recipes.manage");
      assertThat(failsWith(app, "update operations.recipe_version_steps set instruction = 'x' where recipe_id = '" + recipe + "'"))
          .isEqualTo("42501");
      app.rollback();
      bind(app, orgA, actor, null, "recipes.manage");
      assertThat(failsWith(app, "delete from operations.recipes where id = '" + recipe + "'")).isEqualTo("42501");
      app.rollback();
      // recipes.read lê, mas não grava (RLS WITH CHECK).
      bind(app, orgA, actor, null, "recipes.read");
      assertThat(count(app, "select count(*) from operations.recipes")).isEqualTo(1);
      assertThat(failsWith(app, "insert into operations.recipes (id, organization_id, name, name_key, status, draft_dirty,"
          + " created_at, updated_at, version) values (gen_random_uuid(), '" + orgA + "', 'Intrusa', 'intrusa', 'ACTIVE',"
          + " false, now(), now(), 0)")).isEqualTo("42501");
      app.rollback();
      // Nem o dono do contexto apaga rascunho de outra organização.
      bind(app, orgB, actor, null, "recipes.manage");
      try (var statement = app.createStatement()) {
        assertThat(statement.executeUpdate("delete from operations.recipe_draft_items where recipe_id = '" + recipe + "'"))
            .isZero();
      }
      app.rollback();
      // O gatilho repete no banco a compatibilidade de unidade.
      bind(app, orgA, actor, null, "recipes.manage");
      assertThat(failsWith(app, "insert into operations.recipe_draft_items (organization_id, recipe_id, position, ingredient_id,"
          + " quantity, quantity_unit, canonical_quantity) values ('" + orgA + "', '" + recipe + "', 5, '" + flour
          + "', 1, 'ML', 1)")).isEqualTo("P0001");
      app.rollback();
    }
    assertThat(count("select count(*) from operations.recipe_version_items where recipe_id = '" + recipe + "'")).isEqualTo(1);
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

  private static Map<String, Object> nullable(String key, Object value) {
    Map<String, Object> body = new HashMap<>();
    body.put(key, value);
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

  private String product(String token, UUID organization, String name, String sku) {
    Response category = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/categories",
        token, Map.of("name", "Categoria " + sku), Map.of("Idempotency-Key", key()));
    assertThat(category.status()).as(category.body()).isEqualTo(201);
    Map<String, Object> body = new HashMap<>();
    body.put("name", name);
    body.put("sku", sku);
    body.put("categoryId", category.field("id"));
    body.put("basePrice", Map.of("amount", "10.00", "currency", "BRL"));
    Response created = call(client(), HttpMethod.POST, "/api/v1/operations/organizations/" + organization + "/products",
        token, body, Map.of("Idempotency-Key", key()));
    assertThat(created.status()).as(created.body()).isEqualTo(201);
    return created.field("id");
  }

  private Response create(String token, UUID organization, Map<String, Object> body, String key) {
    return call(client(), HttpMethod.POST, recipes(organization), token, body, Map.of("Idempotency-Key", key));
  }

  private Response patch(String token, UUID organization, String recipe, String version, Map<String, Object> body) {
    return call(client(), HttpMethod.PATCH, recipes(organization) + "/" + recipe, token, body,
        Map.of("If-Match", "\"" + version + "\""));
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
