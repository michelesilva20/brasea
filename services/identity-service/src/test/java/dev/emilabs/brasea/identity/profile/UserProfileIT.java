package dev.emilabs.brasea.identity.profile;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.identity.infrastructure.security.IdentityTestJwtConfiguration;
import java.sql.DriverManager;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Executors;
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
class UserProfileIT {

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

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  @Test
  void anonymousCallerCannotReadOrCreateAProfile() {
    var client = client();
    assertProblem(client.get().uri("/api/v1/identity/profiles/me"), 401, "UNAUTHORIZED");
    assertProblem(client.put().uri("/api/v1/identity/profiles/me"), 401, "UNAUTHORIZED");
  }

  @Test
  void provisionIsIdempotentAndPatchUsesTheVersion() {
    var client = client();
    String token = IdentityTestJwtConfiguration.profileToken("ana", "Ana Costa", "ana@localhost", false);
    assertProblem(client.get().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token), 404, "PROFILE_NOT_FOUND");

    var created = client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().toEntity(String.class);
    assertThat(created.getStatusCode().value()).isEqualTo(201);
    assertThat(created.getBody()).contains("\"displayName\":\"Ana Costa\"").contains("\"emailVerified\":false").contains("\"status\":\"ACTIVE\"");
    assertThat(created.getBody()).doesNotContain("eyJ").doesNotContain("access_token");
    String id = created.getBody().split("\"id\":\"")[1].split("\"")[0];
    String etag = created.getHeaders().getETag();

    var again = client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().toEntity(String.class);
    assertThat(again.getStatusCode().value()).isEqualTo(200);
    assertThat(again.getBody()).contains(id);

    assertProblem(
        client.patch().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token)
            .header("Content-Type", "application/json").body("{\"displayName\":\"Ana Lima\"}"),
        428,
        "PROFILE_VERSION_CONFLICT");
    assertProblem(
        client.patch().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token)
            .header("If-Match", etag).header("Content-Type", "application/json")
            .body("{\"displayName\":\"Ana Lima\",\"status\":\"SUSPENDED\",\"issuer\":\"http://evil\",\"subject\":\"other\"}"),
        400,
        "PROFILE_VALIDATION_FAILED");

    var patched = client.patch().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token)
        .header("If-Match", etag).header("Content-Type", "application/json")
        .header("X-User-Id", "outra-pessoa").header("X-Correlation-Id", "profile-patch-001")
        .body("{\"displayName\":\"Ana Lima\"}")
        .retrieve().toEntity(String.class);
    assertThat(patched.getStatusCode().value()).isEqualTo(200);
    assertThat(patched.getBody()).contains("\"displayName\":\"Ana Lima\"").contains(id);
    assertThat(patched.getHeaders().getFirst("X-Correlation-Id")).isEqualTo("profile-patch-001");

    assertProblem(
        client.patch().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token)
            .header("If-Match", etag).header("Content-Type", "application/json").body("{\"displayName\":\"Ana Outra\"}"),
        412,
        "PROFILE_VERSION_CONFLICT");

    Integer persisted = jdbc.queryForObject(
        "select count(*) from identity.user_profiles where external_subject = 'ana' and display_name = 'Ana Lima'", Integer.class);
    Integer audits = jdbc.queryForObject(
        "select count(*) from identity.profile_audit where event_type = 'PROFILE_UPDATED' and changed_fields = 'displayName'", Integer.class);
    assertThat(persisted).isEqualTo(1);
    assertThat(audits).isEqualTo(1);
  }

  @Test
  void concurrentProvisioningKeepsASingleProfile() throws Exception {
    String token = IdentityTestJwtConfiguration.profileToken("bia", "Bia Nunes", "bia@localhost", true);
    var pool = Executors.newFixedThreadPool(2);
    List<Callable<Integer>> calls = List.of(call(token), call(token));
    var results = new ArrayList<Integer>();
    for (var future : pool.invokeAll(calls)) {
      results.add(future.get());
    }
    pool.shutdown();
    assertThat(results).containsOnly(200, 201);
    Integer rows = jdbc.queryForObject("select count(*) from identity.user_profiles where external_subject = 'bia'", Integer.class);
    assertThat(rows).isEqualTo(1);
  }

  @Test
  void anotherSubjectGetsAnotherProfileAndASuspendedProfileCannotChange() throws Exception {
    var client = client();
    String first = IdentityTestJwtConfiguration.profileToken("caio", "Caio Dias", null, false);
    String second = IdentityTestJwtConfiguration.profileToken("dora", "Dora Reis", null, false);
    String firstId = idOf(client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + first).retrieve().toEntity(String.class).getBody());
    String secondId = idOf(client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + second).retrieve().toEntity(String.class).getBody());
    assertThat(firstId).isNotEqualTo(secondId);
    var own = client.get().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + second).retrieve().body(String.class);
    assertThat(own).contains(secondId).doesNotContain(firstId);

    try (var connection = DriverManager.getConnection(postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
        var statement = connection.createStatement()) {
      statement.execute("update identity.user_profiles set status = 'SUSPENDED' where external_subject = 'caio'");
    }
    var suspended = client.get().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + first).retrieve().body(String.class);
    assertThat(suspended).contains("\"status\":\"SUSPENDED\"");
    assertProblem(
        client.patch().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + first)
            .header("If-Match", "\"0\"").header("Content-Type", "application/json").body("{\"displayName\":\"Caio Novo\"}"),
        403,
        "PROFILE_SUSPENDED");
  }

  @Test
  void runtimeCannotChangeTheSchemaOrTheAuditHistory() {
    assertThatThrownBy(() -> jdbc.execute("create table identity.blocked(id integer)")).isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.execute("delete from identity.profile_audit")).isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.execute("delete from identity.flyway_schema_history")).isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.update("update identity.user_profiles set external_subject = 'invadido'"))
        .isInstanceOf(DataAccessException.class);
    assertThatThrownBy(() -> jdbc.update("update identity.user_profiles set external_issuer = 'http://evil.invalid'"))
        .isInstanceOf(DataAccessException.class);
  }

  @Test
  void spoofedIdentityHeadersDoNotSelectTheProfile() {
    var client = client();
    String owner = IdentityTestJwtConfiguration.profileToken("eva", "Eva Luz", null, false);
    client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + owner).retrieve().toBodilessEntity();
    String other = IdentityTestJwtConfiguration.profileToken("felipe", "Felipe Luz", null, false);
    var body = client.get().uri("/api/v1/identity/profiles/me")
        .header("Authorization", "Bearer " + other)
        .header("X-User-Id", "eva")
        .exchange((request, response) -> {
          if (response.getStatusCode().value() == 404) {
            return "missing";
          }
          throw new IllegalStateException("O header forjou um perfil.");
        });
    assertThat(body).isEqualTo("missing");
  }

  private Callable<Integer> call(String token) {
    return () -> {
      try {
        return client().put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().toBodilessEntity().getStatusCode().value();
      } catch (RestClientResponseException exception) {
        return exception.getStatusCode().value();
      }
    };
  }

  private static String idOf(String body) {
    return body.split("\"id\":\"")[1].split("\"")[0];
  }

  private static void assertProblem(RestClient.RequestHeadersSpec<?> spec, int status, String code) {
    assertThatThrownBy(() -> spec.retrieve().toBodilessEntity())
        .isInstanceOf(RestClientResponseException.class)
        .satisfies(error -> {
          var response = (RestClientResponseException) error;
          assertThat(response.getStatusCode().value()).isEqualTo(status);
          assertThat(response.getResponseBodyAsString()).contains("\"code\":\"" + code + "\"");
          assertThat(response.getResponseHeaders().getFirst("X-Correlation-Id")).isNotBlank();
        });
  }
}
