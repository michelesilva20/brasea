package dev.emilabs.brasea.operations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.foundation.adapter.identity.TestAuthorizationPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.security.OperationsTestJwtConfiguration;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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
class OperationsFoundationIT {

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
    registry.add("spring.datasource.hikari.maximum-pool-size", () -> "1");
  }

  @BeforeAll
  static void roles() throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("create role operations_migrator login password '" + MIGRATOR_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("create role operations_app login password '" + APP_PASSWORD + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("grant connect, create on database " + postgres.getDatabaseName() + " to operations_migrator");
      statement.execute("grant connect on database " + postgres.getDatabaseName() + " to operations_app");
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

  @BeforeEach
  void reset() {
    TestAuthorizationPort.reset();
  }

  @Test
  void migrationCreatesSchemaAndRuntimeCannotDdl() throws Exception {
    assertThat(flyway.migrate().migrationsExecuted).isZero();
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var result = statement.executeQuery(
            "select nspname from pg_namespace where nspname = 'operations'")) {
      assertThat(result.next()).isTrue();
    }
    assertThatThrownBy(() -> jdbc.execute("create table operations.forbidden_ddl (id uuid primary key)"))
        .isInstanceOf(Exception.class);
    assertRoleFlags("operations_app");
    assertRoleFlags("operations_migrator");
  }

  @Test
  void rlsFixtureIsolatesOrganizationsAndClearsLocalContext() throws Exception {
    createFixture();
    UUID orgA = UUID.randomUUID();
    UUID orgB = UUID.randomUUID();
    UUID profile = UUID.randomUUID();
    UUID unitA = UUID.randomUUID();
    insertFixture(orgA, unitA, "alpha");
    insertFixture(orgB, UUID.randomUUID(), "beta");

    TransactionTemplate tx = new TransactionTemplate(transactions);
    Integer visible = tx.execute(status -> {
      bind(profile, orgA, unitA);
      return jdbc.queryForObject("select count(*) from operations.rls_probe", Integer.class);
    });
    assertThat(visible).isEqualTo(1);

    Integer missing = tx.execute(status -> jdbc.queryForObject("select count(*) from operations.rls_probe", Integer.class));
    assertThat(missing).isZero();

    Integer foreign = tx.execute(status -> {
      bind(profile, orgB, null);
      return jdbc.queryForObject("select count(*) from operations.rls_probe", Integer.class);
    });
    assertThat(foreign).isEqualTo(1);

    Integer afterRollback = tx.execute(status -> {
      bind(profile, orgA, unitA);
      status.setRollbackOnly();
      return jdbc.queryForObject("select count(*) from operations.rls_probe", Integer.class);
    });
    assertThat(afterRollback).isEqualTo(1);

    Integer reused = tx.execute(status -> jdbc.queryForObject("select count(*) from operations.rls_probe", Integer.class));
    assertThat(reused).isZero();
  }

  @Test
  void protectedContextRequiresTokenAudienceAndAuthorizedDecision() {
    UUID organizationId = UUID.randomUUID();
    UUID profileId = UUID.randomUUID();
    TestAuthorizationPort.next = new AuthorizedTenant(profileId, organizationId, null, "catalog.read", null);
    String token = OperationsTestJwtConfiguration.token("subject-a", List.of(OperationsTestJwtConfiguration.AUDIENCE), Instant.now().plusSeconds(300));
    String body = client().get()
        .uri("/api/v1/operations/context?organizationId=" + organizationId)
        .header("Authorization", "Bearer " + token)
        .header("X-Correlation-Id", "ops-context-001")
        .header("X-User-Id", "forged")
        .retrieve()
        .body(String.class);
    assertThat(body).contains(profileId.toString()).contains(organizationId.toString()).doesNotContain("forged").doesNotContain(token);
    assertThat(TestAuthorizationPort.called).isTrue();
    assertThat(TestAuthorizationPort.receivedToken).isEqualTo(token);
    assertThat(TestAuthorizationPort.receivedCorrelation).isEqualTo("ops-context-001");
  }

  @Test
  void securityRejectsMissingInvalidExpiredWrongAudienceAndIdentityOnlyTokens() {
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID()), 401, "AUTHENTICATION_REQUIRED");
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID())
        .header("Authorization", "Bearer not-a-jwt"), 401, "AUTHENTICATION_REQUIRED");
    String expired = OperationsTestJwtConfiguration.token("subject", List.of(OperationsTestJwtConfiguration.AUDIENCE), Instant.now().minusSeconds(30));
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID())
        .header("Authorization", "Bearer " + expired), 401, "AUTHENTICATION_REQUIRED");
    String wrongAudience = OperationsTestJwtConfiguration.token("subject", List.of("brasea-identity"), Instant.now().plusSeconds(300));
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID())
        .header("Authorization", "Bearer " + wrongAudience), 401, "AUTHENTICATION_REQUIRED");
    String wrongIssuer = OperationsTestJwtConfiguration.token(
        "subject", "http://evil.example/realms/brasea", List.of(OperationsTestJwtConfiguration.AUDIENCE), Instant.now().plusSeconds(300), Instant.now());
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID())
        .header("Authorization", "Bearer " + wrongIssuer), 401, "AUTHENTICATION_REQUIRED");
    String foreignKey = OperationsTestJwtConfiguration.tokenSignedByAnotherKey("subject");
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + UUID.randomUUID())
        .header("Authorization", "Bearer " + foreignKey), 401, "AUTHENTICATION_REQUIRED");
  }

  @Test
  void identityFailuresStayFailClosed() {
    UUID organizationId = UUID.randomUUID();
    String token = OperationsTestJwtConfiguration.token("subject", List.of(OperationsTestJwtConfiguration.AUDIENCE), Instant.now().plusSeconds(300));
    TestAuthorizationPort.failure = AuthorizationFailure.unavailable();
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + organizationId)
        .header("Authorization", "Bearer " + token), 503, "IDENTITY_UNAVAILABLE");
    TestAuthorizationPort.reset();
    TestAuthorizationPort.failure = AuthorizationFailure.timeout();
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + organizationId)
        .header("Authorization", "Bearer " + token), 504, "AUTHORIZATION_TIMEOUT");
    TestAuthorizationPort.reset();
    TestAuthorizationPort.failure = AuthorizationFailure.denied();
    assertProblem(client().get().uri("/api/v1/operations/context?organizationId=" + organizationId)
        .header("Authorization", "Bearer " + token), 403, "ACCESS_DENIED");
  }

  @Test
  void healthIsPublic() {
    String body = client().get().uri("/actuator/health").retrieve().body(String.class);
    assertThat(body).contains("\"status\":\"UP\"");
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private void bind(UUID profileId, UUID organizationId, UUID unitId) {
    jdbc.queryForObject("select set_config('brasea.profile_id', ?, true)", String.class, profileId.toString());
    jdbc.queryForObject("select set_config('brasea.organization_id', ?, true)", String.class, organizationId.toString());
    jdbc.queryForObject("select set_config('brasea.unit_id', ?, true)", String.class, unitId == null ? "" : unitId.toString());
    jdbc.queryForObject("select set_config('brasea.permission', ?, true)", String.class, "catalog.read");
  }

  private void createFixture() throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("""
          create table if not exists operations.rls_probe (
            id uuid primary key,
            organization_id uuid not null,
            business_unit_id uuid,
            label text not null
          )
          """);
      statement.execute("alter table operations.rls_probe owner to operations_migrator");
      statement.execute("revoke all on table operations.rls_probe from public");
      statement.execute("grant select, insert, update, delete on table operations.rls_probe to operations_app");
      statement.execute("alter table operations.rls_probe enable row level security");
      statement.execute("alter table operations.rls_probe force row level security");
      statement.execute("drop policy if exists rls_probe_select on operations.rls_probe");
      statement.execute("""
          create policy rls_probe_select on operations.rls_probe
            for select to operations_app
            using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid)
          """);
      statement.execute("drop policy if exists rls_probe_write on operations.rls_probe");
      statement.execute("""
          create policy rls_probe_write on operations.rls_probe
            for all to operations_app
            using (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid)
            with check (organization_id = nullif(current_setting('brasea.organization_id', true), '')::uuid)
          """);
    }
  }

  private void insertFixture(UUID organizationId, UUID unitId, String label) throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("insert into operations.rls_probe (id, organization_id, business_unit_id, label) values ('"
          + UUID.randomUUID() + "', '" + organizationId + "', '" + unitId + "', '" + label + "')");
    }
  }

  private void assertRoleFlags(String role) throws Exception {
    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var result = statement.executeQuery(
            "select rolsuper, rolbypassrls, rolcreatedb, rolcreaterole from pg_roles where rolname = '" + role + "'")) {
      assertThat(result.next()).isTrue();
      assertThat(result.getBoolean(1)).isFalse();
      assertThat(result.getBoolean(2)).isFalse();
      assertThat(result.getBoolean(3)).isFalse();
      assertThat(result.getBoolean(4)).isFalse();
    }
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
