package dev.emilabs.brasea.identity.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.identity.infrastructure.security.IdentityTestJwtConfiguration;
import java.sql.DriverManager;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class OrganizationIT {

  private static final String MIGRATOR_PASSWORD = "migrator-secret";
  private static final String APP_PASSWORD = "app-secret";

  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.7");

  @DynamicPropertySource
  static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", () -> "identity_app");
    registry.add("spring.datasource.password", () -> APP_PASSWORD);
    registry.add("spring.flyway.url", postgres::getJdbcUrl);
    registry.add("spring.flyway.user", () -> "identity_migrator");
    registry.add("spring.flyway.password", () -> MIGRATOR_PASSWORD);
    registry.add("spring.datasource.hikari.maximum-pool-size", () -> "1");
  }

  @BeforeAll
  static void roles() throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("create role identity_migrator login password '" + MIGRATOR_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("create role identity_app login password '" + APP_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("grant connect, create on database " + postgres.getDatabaseName() + " to identity_migrator");
      statement.execute("grant connect on database " + postgres.getDatabaseName() + " to identity_app");
    }
  }

  @LocalServerPort
  private int port;

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private PlatformTransactionManager transactions;

  @Autowired
  private Flyway flyway;

  @Test
  void onboardingIsAtomicIdempotentAndIsolated() throws Exception {
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    var client = client();
    String alice = IdentityTestJwtConfiguration.profileToken("alice", "Alice Costa", "alice@localhost", true);
    String bruno = IdentityTestJwtConfiguration.profileToken("bruno", "Bruno Costa", "bruno@localhost", true);
    provision(client, alice);
    provision(client, bruno);

    assertProblem(client.post().uri("/api/v1/identity/organizations"), 401, "UNAUTHORIZED");
    assertProblem(
        client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice)
            .header("Content-Type", "application/json").body(payload("Casa Invalida", "America/Sao_Paulo")),
        400,
        "ORGANIZATION_VALIDATION_FAILED");
    assertProblem(
        client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice)
            .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-massa-0001")
            .body("{\"organization\":{\"displayName\":\"Casa Massa\",\"businessType\":\"CAFE\",\"countryCode\":\"BR\",\"defaultCurrency\":\"BRL\",\"ownerId\":\""
                + UUID.randomUUID() + "\"},\"firstUnit\":{\"displayName\":\"Unidade\",\"timeZone\":\"America/Sao_Paulo\"},\"role\":\"OWNER\"}"),
        400,
        "ORGANIZATION_VALIDATION_FAILED");

    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice)
        .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-alice-0001")
        .header("X-Correlation-Id", "org-create-001").header("X-Organization-Id", UUID.randomUUID().toString())
        .body(payload("Casa Alice", "America/Sao_Paulo")).retrieve().toEntity(String.class);
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    assertThat(created.getBody()).contains("\"displayName\":\"Casa Alice\"").contains("\"role\":\"OWNER\"").contains("\"status\":\"ACTIVE\"");
    assertThat(created.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("org-create-001");
    String aliceOrg = idOf(created.getBody(), "organization");
    String aliceUnit = idOf(created.getBody(), "firstUnit");

    var replay = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice)
        .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-alice-0001")
        .body(payload("Casa Alice", "America/Sao_Paulo")).retrieve().toEntity(String.class);
    assertThat(replay.getStatusCode().value()).isEqualTo(201);
    assertThat(replay.getBody()).isEqualTo(created.getBody());
    assertProblem(
        client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice)
            .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-alice-0001")
            .body(payload("Casa Diferente", "America/Sao_Paulo")),
        409,
        "IDEMPOTENCY_CONFLICT");

    var brunoCreated = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + bruno)
        .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-alice-0001")
        .body(payload("Casa Bruno", "America/Manaus")).retrieve().toEntity(String.class);
    String brunoOrg = idOf(brunoCreated.getBody(), "organization");
    String brunoUnit = idOf(brunoCreated.getBody(), "firstUnit");
    assertThat(brunoOrg).isNotEqualTo(aliceOrg);

    String aliceList = client.get().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + alice).retrieve().body(String.class);
    assertThat(aliceList).contains(aliceOrg).doesNotContain(brunoOrg);
    String brunoList = client.get().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + bruno).retrieve().body(String.class);
    assertThat(brunoList).contains(brunoOrg).doesNotContain(aliceOrg);

    assertProblem(client.get().uri("/api/v1/identity/organizations/" + brunoOrg).header("Authorization", "Bearer " + alice), 404, "ORGANIZATION_NOT_FOUND");
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + brunoOrg + "/units").header("Authorization", "Bearer " + alice), 404, "ORGANIZATION_NOT_FOUND");
    assertProblem(
        client.patch().uri("/api/v1/identity/organizations/" + brunoOrg).header("Authorization", "Bearer " + alice)
            .header("If-Match", "\"0\"").header("Content-Type", "application/json").body("{\"displayName\":\"Casa Invadida\"}"),
        404,
        "ORGANIZATION_NOT_FOUND");
    assertProblem(
        client.get().uri("/api/v1/identity/organizations/" + aliceOrg + "/units/" + brunoUnit).header("Authorization", "Bearer " + alice),
        404,
        "BUSINESS_UNIT_NOT_FOUND");

    assertProblem(
        client.patch().uri("/api/v1/identity/organizations/" + aliceOrg).header("Authorization", "Bearer " + alice)
            .header("Content-Type", "application/json").body("{\"displayName\":\"Casa Alice Norte\"}"),
        428,
        "VERSION_CONFLICT");
    var patched = client.patch().uri("/api/v1/identity/organizations/" + aliceOrg).header("Authorization", "Bearer " + alice)
        .header("If-Match", "\"0\"").header("Content-Type", "application/json").body("{\"displayName\":\"Casa Alice Norte\"}")
        .retrieve().toEntity(String.class);
    assertThat(patched.getBody()).contains("\"version\":1");
    var unchanged = client.patch().uri("/api/v1/identity/organizations/" + aliceOrg).header("Authorization", "Bearer " + alice)
        .header("If-Match", patched.getHeaders().getETag()).header("Content-Type", "application/json")
        .body("{\"displayName\":\"Casa Alice Norte\"}").retrieve().toEntity(String.class);
    assertThat(unchanged.getHeaders().getETag()).isEqualTo(patched.getHeaders().getETag());

    var secondUnit = client.post().uri("/api/v1/identity/organizations/" + aliceOrg + "/units").header("Authorization", "Bearer " + alice)
        .header("Content-Type", "application/json").header("Idempotency-Key", "unit-alice-norte-01")
        .body("{\"displayName\":\"Unidade Norte\",\"city\":\"Santos\",\"timeZone\":\"America/Sao_Paulo\"}")
        .retrieve().toEntity(String.class);
    assertThat(secondUnit.getStatusCode().value()).isEqualTo(201);
    assertProblem(
        client.post().uri("/api/v1/identity/organizations/" + brunoOrg + "/units").header("Authorization", "Bearer " + alice)
            .header("Content-Type", "application/json").header("Idempotency-Key", "unit-alice-invasao")
            .body("{\"displayName\":\"Unidade Invasora\",\"timeZone\":\"America/Sao_Paulo\"}"),
        404,
        "ORGANIZATION_NOT_FOUND");

    Integer orgs = count("select count(*) from identity.organizations where display_name in ('Casa Alice Norte', 'Casa Bruno')");
    Integer owners = count("select count(*) from identity.memberships m join identity.organizations o on o.id = m.organization_id where o.display_name in ('Casa Alice Norte', 'Casa Bruno') and m.role = 'OWNER'");
    Integer units = count("select count(*) from identity.business_units u join identity.organizations o on o.id = u.organization_id where o.display_name in ('Casa Alice Norte', 'Casa Bruno')");
    Integer audits = count("select count(*) from identity.organization_audit a join identity.organizations o on o.id = a.organization_id where a.event_type = 'ORGANIZATION_CREATED' and o.display_name in ('Casa Alice Norte', 'Casa Bruno')");
    Integer updates = count("select count(*) from identity.organization_audit a join identity.organizations o on o.id = a.organization_id where a.event_type = 'ORGANIZATION_UPDATED' and o.display_name = 'Casa Alice Norte'");
    assertThat(orgs).isEqualTo(2);
    assertThat(owners).isEqualTo(2);
    assertThat(units).isEqualTo(3);
    assertThat(audits).isEqualTo(2);
    assertThat(updates).isEqualTo(1);

    var pool = Executors.newFixedThreadPool(2);
    List<Callable<Integer>> calls = List.of(race(alice), race(alice));
    var results = new ArrayList<Integer>();
    for (var future : pool.invokeAll(calls)) {
      results.add(future.get());
    }
    pool.shutdown();
    assertThat(results).containsOnly(201);
    assertThat(count("select count(*) from identity.organizations where display_name = 'Casa Paralela'")).isEqualTo(1);

    assertThatThrownBy(() -> jdbc.execute("create table identity.blocked(id integer)")).isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.execute("delete from identity.organization_audit")).isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.execute("update identity.organization_audit set changed_fields = 'x'")).isInstanceOf(DataAccessException.class);
  }

  @Test
  void rowSecurityFailsClosedAndDoesNotLeakAcrossConnections() throws Exception {
    var client = client();
    String token = IdentityTestJwtConfiguration.profileToken("clara", "Clara Luz", null, false);
    provision(client, token);
    client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + token)
        .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-clara-0001")
        .body(payload("Casa Clara", "America/Sao_Paulo")).retrieve().toBodilessEntity();
    String profileId = countText("select id::text from identity.user_profiles where external_subject = 'clara'");

    var tx = new TransactionTemplate(transactions);
    Integer visible = tx.execute(status -> {
      jdbc.queryForObject("select set_config('brasea.profile_id', ?, true)", String.class, profileId);
      return jdbc.queryForObject("select count(*) from identity.organizations", Integer.class);
    });
    Integer reused = tx.execute(status -> jdbc.queryForObject("select count(*) from identity.organizations", Integer.class));
    assertThat(visible).isEqualTo(1);
    assertThat(reused).isZero();

    tx.executeWithoutResult(status -> {
      jdbc.queryForObject("select set_config('brasea.profile_id', 'contexto-invalido', true)", String.class);
      assertThatThrownBy(() -> jdbc.queryForObject("select count(*) from identity.organizations", Integer.class))
          .isInstanceOf(DataAccessException.class);
      status.setRollbackOnly();
    });

    String organizationId = countText("select id::text from identity.organizations where display_name = 'Casa Clara'");
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("update identity.memberships set status = 'INACTIVE' where organization_id = '" + organizationId + "'");
    }
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + organizationId).header("Authorization", "Bearer " + token), 404, "ORGANIZATION_NOT_FOUND");
  }

  @Test
  void failedOnboardingLeavesNoRowsAndASuspendedProfileCannotCreate() throws Exception {
    var client = client();
    String token = IdentityTestJwtConfiguration.profileToken("davi", "Davi Luz", null, false);
    provision(client, token);
    assertProblem(
        client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-davi-falha1")
            .body(payload("Casa Davi", "Offset/Invalido")),
        400,
        "BUSINESS_UNIT_VALIDATION_FAILED");
    assertThat(count("select count(*) from identity.organizations where display_name = 'Casa Davi'")).isZero();
    assertThat(count("select count(*) from identity.idempotency_records where idempotency_key = 'onboarding-davi-falha1'")).isZero();

    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("update identity.user_profiles set status = 'SUSPENDED' where external_subject = 'davi'");
    }
    assertProblem(
        client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-davi-0002")
            .body(payload("Casa Davi", "America/Sao_Paulo")),
        403,
        "PROFILE_SUSPENDED");
  }

  @Test
  void bootstrapCannotReachAnotherTenantAndDiesWithTheTransaction() throws Exception {
    var client = client();
    String eden = IdentityTestJwtConfiguration.profileToken("eden", "Eden Luz", null, true);
    String fabio = IdentityTestJwtConfiguration.profileToken("fabio", "Fabio Luz", null, true);
    provision(client, eden);
    provision(client, fabio);
    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + eden)
        .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-eden-00001")
        .body(payload("Casa Eden", "America/Sao_Paulo")).retrieve().toEntity(String.class);
    String edenOrg = idOf(created.getBody(), "organization");
    String fabioProfile = countText("select id::text from identity.user_profiles where external_subject = 'fabio'");
    var tx = new TransactionTemplate(transactions);

    Integer visible = tx.execute(status -> withBootstrap(fabioProfile, () ->
        jdbc.queryForObject("select count(*) from identity.organizations where id = cast(? as uuid)", Integer.class, edenOrg)));
    Integer renamed = tx.execute(status -> withBootstrap(fabioProfile, () ->
        jdbc.update("update identity.organizations set display_name = 'Casa Invadida' where id = cast(? as uuid)", edenOrg)));
    Integer audits = tx.execute(status -> withBootstrap(fabioProfile, () ->
        jdbc.queryForObject("select count(*) from identity.organization_audit where organization_id = cast(? as uuid)", Integer.class, edenOrg)));
    Integer receipts = tx.execute(status -> withBootstrap(fabioProfile, () ->
        jdbc.queryForObject("select count(*) from identity.idempotency_records where idempotency_key = 'onboarding-eden-00001'", Integer.class)));
    assertThat(visible).isZero();
    assertThat(renamed).isZero();
    assertThat(audits).isZero();
    assertThat(receipts).isZero();
    assertThatThrownBy(() -> tx.execute(status -> withBootstrap(fabioProfile, () -> jdbc.update(
        "insert into identity.memberships (id, organization_id, user_profile_id, role, status, created_at, updated_at) values (cast(? as uuid), cast(? as uuid), cast(? as uuid), 'OWNER', 'ACTIVE', now(), now())",
        UUID.randomUUID().toString(), edenOrg, fabioProfile))))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> tx.execute(status -> withBootstrap(fabioProfile, () -> jdbc.update(
        "insert into identity.business_units (id, organization_id, display_name, city, time_zone, status, created_at, updated_at, version) values (cast(? as uuid), cast(? as uuid), 'Unidade Invasora', 'Campinas', 'America/Sao_Paulo', 'ACTIVE', now(), now(), 0)",
        UUID.randomUUID().toString(), edenOrg))))
        .isInstanceOf(DataAccessException.class);

    tx.execute(status -> withBootstrap(fabioProfile, () -> {
      jdbc.update(
          "insert into identity.organizations (id, display_name, business_type, status, country_code, default_currency, created_by_profile_id, created_at, updated_at, version) values (cast(? as uuid), 'Casa Rollback', 'CAFE', 'ACTIVE', 'BR', 'BRL', cast(? as uuid), now(), now(), 0)",
          UUID.randomUUID().toString(), fabioProfile);
      status.setRollbackOnly();
      return null;
    }));
    assertThat(count("select count(*) from identity.organizations where display_name = 'Casa Rollback'")).isZero();
    Integer reused = tx.execute(status -> jdbc.queryForObject("select count(*) from identity.organizations", Integer.class));
    assertThat(reused).isZero();
    assertThat(count("select count(*) from identity.organizations where display_name = 'Casa Invadida'")).isZero();
  }

  @Test
  void rolesAreDeniedByDefaultAndRevocationDoesNotWaitForLogin() throws Exception {
    var client = client();
    String owner = IdentityTestJwtConfiguration.profileToken("dona", "Dona Aurora", "dona@localhost", true);
    String manager = IdentityTestJwtConfiguration.profileToken("gerente", "Gestor Aurora", "gestor@localhost", true);
    String cashier = IdentityTestJwtConfiguration.profileToken("caixa", "Caixa Aurora", "caixa@localhost", true);
    String kitchen = IdentityTestJwtConfiguration.profileToken("cozinha", "Cozinha Aurora", "cozinha@localhost", true);
    String outsider = IdentityTestJwtConfiguration.profileToken("fora", "Fora Aurora", "fora@localhost", true);
    provision(client, owner);
    provision(client, manager);
    provision(client, cashier);
    provision(client, kitchen);
    provision(client, outsider);
    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "rbac-onboarding-001")
        .body(payload("Casa Papéis", "America/Sao_Paulo")).retrieve().toEntity(String.class);
    String organizationId = idOf(created.getBody(), "organization");
    String firstUnit = idOf(created.getBody(), "firstUnit");
    var second = client.post().uri("/api/v1/identity/organizations/" + organizationId + "/units").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "rbac-unit-0000002")
        .body("{\"displayName\":\"Unidade Reservada\",\"city\":\"Santos\",\"timeZone\":\"America/Sao_Paulo\"}")
        .retrieve().toEntity(String.class);
    String hiddenUnit = rootId(second.getBody());
    String managerId = profileId(client, manager);
    String cashierId = profileId(client, cashier);
    String kitchenId = profileId(client, kitchen);

    assertProblem(client.post().uri("/api/v1/identity/organizations/" + organizationId + "/members").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "rbac-owner-denied1")
        .body(memberBody(cashierId, "OWNER", firstUnit)).header("X-Organization-Id", organizationId), 400, "ORGANIZATION_VALIDATION_FAILED");
    var cashierMembership = assign(client, owner, organizationId, cashierId, "CASHIER", firstUnit, "rbac-cashier-0001");
    assign(client, owner, organizationId, managerId, "MANAGER", firstUnit, "rbac-manager-0001");
    assign(client, owner, organizationId, kitchenId, "KITCHEN", firstUnit, "rbac-kitchen-0001");

    String cashierContext = client.get().uri("/api/v1/identity/organizations/" + organizationId + "/context")
        .header("Authorization", "Bearer " + cashier).header("X-User-Id", managerId).retrieve().body(String.class);
    assertThat(cashierContext).contains("\"role\":\"CASHIER\"").contains("pos.access").doesNotContain("membership.read");
    String kitchenContext = client.get().uri("/api/v1/identity/organizations/" + organizationId + "/units/" + firstUnit + "/context")
        .header("Authorization", "Bearer " + kitchen).retrieve().body(String.class);
    assertThat(kitchenContext).contains("kitchen.access").doesNotContain("pos.access");
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + organizationId + "/units/" + hiddenUnit + "/context")
        .header("Authorization", "Bearer " + cashier), 404, "BUSINESS_UNIT_NOT_FOUND");
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + organizationId + "/members")
        .header("Authorization", "Bearer " + cashier), 403, "ORGANIZATION_ACCESS_DENIED");
    assertProblem(client.post().uri("/api/v1/identity/organizations/" + organizationId + "/members").header("Authorization", "Bearer " + manager)
        .header("Content-Type", "application/json").header("Idempotency-Key", "rbac-manager-assign")
        .body(memberBody(cashierId, "MANAGER", firstUnit)), 403, "ORGANIZATION_ACCESS_DENIED");
    String members = client.get().uri("/api/v1/identity/organizations/" + organizationId + "/members")
        .header("Authorization", "Bearer " + manager).retrieve().body(String.class);
    assertThat(members).contains("CASHIER").doesNotContain("@");

    String membershipId = rootId(cashierMembership.getBody());
    client.patch().uri("/api/v1/identity/organizations/" + organizationId + "/members/" + membershipId)
        .header("Authorization", "Bearer " + owner).header("Content-Type", "application/json").header("If-Match", "\"0\"")
        .body("{\"role\":\"CASHIER\",\"status\":\"SUSPENDED\",\"unitIds\":[\"" + firstUnit + "\"]}").retrieve().toBodilessEntity();
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + organizationId + "/context")
        .header("Authorization", "Bearer " + cashier), 404, "ORGANIZATION_NOT_FOUND");
    client.patch().uri("/api/v1/identity/organizations/" + organizationId + "/members/" + membershipId)
        .header("Authorization", "Bearer " + owner).header("Content-Type", "application/json").header("If-Match", "\"1\"")
        .body("{\"role\":\"CASHIER\",\"status\":\"ACTIVE\",\"unitIds\":[\"" + firstUnit + "\"]}").retrieve().toBodilessEntity();
    assertThat(client.get().uri("/api/v1/identity/organizations/" + organizationId + "/context")
        .header("Authorization", "Bearer " + cashier).retrieve().body(String.class)).contains("\"role\":\"CASHIER\"");
    assertProblem(client.get().uri("/api/v1/identity/organizations/" + organizationId + "/context")
        .header("Authorization", "Bearer " + outsider), 404, "ORGANIZATION_NOT_FOUND");
  }

  private static org.springframework.http.ResponseEntity<String> assign(
      RestClient client, String token, String organizationId, String profileId, String role, String unitId, String key) {
    var response = client.post().uri("/api/v1/identity/organizations/" + organizationId + "/members")
        .header("Authorization", "Bearer " + token).header("Content-Type", "application/json").header("Idempotency-Key", key)
        .body(memberBody(profileId, role, unitId)).retrieve().toEntity(String.class);
    assertThat(response.getStatusCode().value()).isEqualTo(201);
    return response;
  }

  private static String memberBody(String profileId, String role, String unitId) {
    return "{\"userProfileId\":\"" + profileId + "\",\"role\":\"" + role + "\",\"unitIds\":[\"" + unitId + "\"]}";
  }

  private static String profileId(RestClient client, String token) {
    String body = client.get().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().body(String.class);
    return body.substring(body.indexOf("\"id\":\"") + 6).split("\"")[0];
  }

  private <T> T withBootstrap(String profileId, java.util.function.Supplier<T> work) {
    jdbc.queryForObject("select set_config('brasea.profile_id', ?, true)", String.class, profileId);
    jdbc.queryForObject("select set_config('brasea.bootstrap', ?, true)", String.class, "organization");
    return work.get();
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private static void provision(RestClient client, String token) {
    client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().toBodilessEntity();
  }

  private static String payload(String name, String timeZone) {
    return "{\"organization\":{\"displayName\":\"" + name + "\",\"businessType\":\"CAFE\",\"countryCode\":\"BR\",\"defaultCurrency\":\"BRL\"},"
        + "\"firstUnit\":{\"displayName\":\"Unidade Inicial\",\"city\":\"Campinas\",\"timeZone\":\"" + timeZone + "\"}}";
  }

  private Callable<Integer> race(String token) {
    return () -> {
      try {
        return client().post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json").header("Idempotency-Key", "onboarding-paralela-01")
            .body(payload("Casa Paralela", "America/Sao_Paulo")).retrieve().toBodilessEntity().getStatusCode().value();
      } catch (RestClientResponseException exception) {
        return exception.getStatusCode().value();
      }
    };
  }

  private Integer count(String sql) throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var result = statement.executeQuery(sql)) {
      result.next();
      return result.getInt(1);
    }
  }

  private String countText(String sql) throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var result = statement.executeQuery(sql)) {
      result.next();
      return result.getString(1);
    }
  }

  private static String rootId(String body) {
    return body.substring(body.indexOf("\"id\":\"") + 6).split("\"")[0];
  }

  private static String idOf(String body, String objectName) {
    String marker = "\"" + objectName + "\":{\"id\":\"";
    return body.substring(body.indexOf(marker) + marker.length()).split("\"")[0];
  }

  private static void assertProblem(RestClient.RequestHeadersSpec<?> spec, int status, String code) {
    assertThatThrownBy(() -> spec.retrieve().toBodilessEntity())
        .isInstanceOf(RestClientResponseException.class)
        .satisfies(error -> {
          var response = (RestClientResponseException) error;
          assertThat(response.getStatusCode().value()).isEqualTo(status);
          assertThat(response.getResponseBodyAsString()).contains("\"code\":\"" + code + "\"");
        });
  }
}
