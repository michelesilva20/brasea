package dev.emilabs.brasea.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.identity.infrastructure.security.IdentityTestJwtConfiguration;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.List;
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
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class IdentityFoundationIT {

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
  }

  @BeforeAll
  static void roles() throws Exception {
    try (var connection = DriverManager.getConnection(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute(
          "create role identity_migrator login password '" + MIGRATOR_PASSWORD
              + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute(
          "create role identity_app login password '" + APP_PASSWORD
              + "' nosuperuser nobypassrls nocreatedb nocreaterole");
      statement.execute("grant connect, create on database " + postgres.getDatabaseName() + " to identity_migrator");
      statement.execute("grant connect on database " + postgres.getDatabaseName() + " to identity_app");
    }
  }

  @LocalServerPort
  private int port;

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private Flyway flyway;

  @Test
  void runtimeRoleIsRestrictedAndMigrationsStayWithTheMigrator() throws Exception {
    assertThat(jdbc.queryForObject("select current_user", String.class)).isEqualTo("identity_app");
    assertThatThrownBy(() -> jdbc.execute("create table identity.should_not_exist(id integer)"))
        .isInstanceOf(DataAccessException.class);

    try (var connection = DriverManager.getConnection(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var roles = statement.executeQuery(
            "select rolname, rolsuper, rolbypassrls from pg_roles "
                + "where rolname in ('identity_app', 'identity_migrator') order by rolname")) {
      assertThat(roles.next()).isTrue();
      assertThat(roles.getString("rolname")).isEqualTo("identity_app");
      assertThat(roles.getBoolean("rolsuper")).isFalse();
      assertThat(roles.getBoolean("rolbypassrls")).isFalse();
      assertThat(roles.next()).isTrue();
      assertThat(roles.getString("rolname")).isEqualTo("identity_migrator");
      assertThat(roles.getBoolean("rolsuper")).isFalse();
      assertThat(roles.getBoolean("rolbypassrls")).isFalse();
    }

    try (var connection = DriverManager.getConnection(
            postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement();
        var history = statement.executeQuery(
            "select version from identity.flyway_schema_history where success order by installed_rank")) {
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isNull();
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("1");
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("2");
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("3");
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("4");
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("5");
      assertThat(history.next()).isTrue();
      assertThat(history.getString("version")).isEqualTo("6");
      assertThat(history.next()).isFalse();
    }
    assertThat(flyway.migrate().migrationsExecuted).isZero();
  }

  @Test
  void healthStaysPublicAndOtherPathsRequireAuthentication() {
    var client = RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    var health = client.get().uri("/actuator/health").retrieve().toEntity(String.class);
    assertThat(health.getStatusCode().value()).isEqualTo(200);
    assertThat(health.getBody()).contains("\"status\":\"UP\"");
    assertThat(health.getHeaders().getFirst("X-Correlation-Id")).isNotBlank();
    assertThat(health.getBody()).doesNotContain(APP_PASSWORD).doesNotContain(MIGRATOR_PASSWORD);

    var denied = assertThatThrownBy(() -> client.get().uri("/organizations").retrieve().toBodilessEntity())
        .isInstanceOf(RestClientResponseException.class)
        .actual();
    var response = (RestClientResponseException) denied;
    assertThat(response.getStatusCode().value()).isEqualTo(401);
    assertThat(response.getResponseHeaders().getContentType().toString()).startsWith("application/problem+json");
    assertThat(response.getResponseBodyAsString()).contains("UNAUTHORIZED").doesNotContain(APP_PASSWORD);
  }

  @Test
  void resourceServerAcceptsOnlyTheAuthorizedAccessToken() {
    var client = RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    String valid = IdentityTestJwtConfiguration.token(
        "subject-dev", IdentityTestJwtConfiguration.ISSUER, List.of(IdentityTestJwtConfiguration.AUDIENCE),
        Instant.now().plusSeconds(300), Instant.now().minusSeconds(5));

    var accepted = client.get().uri("/api/v1/identity/whoami")
        .header("Authorization", "Bearer " + valid)
        .header("X-User-Id", "spoofed-user")
        .retrieve()
        .toEntity(String.class);
    assertThat(accepted.getStatusCode().value()).isEqualTo(200);
    assertThat(accepted.getBody()).contains("subject-dev").contains("brasea-identity");
    assertThat(accepted.getBody()).doesNotContain(valid).doesNotContain("spoofed-user");

    assertUnauthorized(client, null);
    assertUnauthorized(client, IdentityTestJwtConfiguration.token(
        "subject-dev", IdentityTestJwtConfiguration.ISSUER, List.of(IdentityTestJwtConfiguration.AUDIENCE),
        Instant.now().minusSeconds(60), Instant.now().minusSeconds(120)));
    assertUnauthorized(client, IdentityTestJwtConfiguration.token(
        "subject-dev", "http://localhost:8180/realms/master", List.of(IdentityTestJwtConfiguration.AUDIENCE),
        Instant.now().plusSeconds(300), null));
    assertUnauthorized(client, IdentityTestJwtConfiguration.token(
        "subject-dev", "http://127.0.0.1/realms/other", List.of(IdentityTestJwtConfiguration.AUDIENCE),
        Instant.now().plusSeconds(300), null));
    assertUnauthorized(client, IdentityTestJwtConfiguration.token(
        "subject-dev", IdentityTestJwtConfiguration.ISSUER, List.of("brasea-gateway"),
        Instant.now().plusSeconds(300), null));
    assertUnauthorized(client, IdentityTestJwtConfiguration.tokenSignedByAnotherKey("subject-dev"));
    assertUnauthorized(client, IdentityTestJwtConfiguration.token(
        "subject-dev", IdentityTestJwtConfiguration.ISSUER, List.of(IdentityTestJwtConfiguration.AUDIENCE),
        Instant.now().plusSeconds(300), Instant.now().plusSeconds(120)));
  }

  private static void assertUnauthorized(RestClient client, String token) {
    RestClient.RequestHeadersSpec<?> spec = token == null
        ? client.get().uri("/api/v1/identity/whoami")
        : client.get().uri("/api/v1/identity/whoami").header("Authorization", "Bearer " + token);
    var denied = assertThatThrownBy(() -> spec.retrieve().toBodilessEntity())
        .isInstanceOf(RestClientResponseException.class)
        .actual();
    var response = (RestClientResponseException) denied;
    assertThat(response.getStatusCode().value()).isEqualTo(401);
    assertThat(response.getResponseBodyAsString()).doesNotContain("eyJ");
  }
}
