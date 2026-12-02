package dev.emilabs.brasea.identity.organization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.identity.infrastructure.security.IdentityTestJwtConfiguration;
import java.sql.DriverManager;
import java.util.UUID;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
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
class InternalAuthorizationIT {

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

  @Test
  void serviceCallerDecidesAgainstVerifiedUserToken() {
    var client = client();
    String owner = IdentityTestJwtConfiguration.profileToken("owner-ops", "Owner Ops", "owner-ops@localhost", true);
    String manager = IdentityTestJwtConfiguration.profileToken("manager-ops", "Manager Ops", "manager-ops@localhost", true);
    String cashier = IdentityTestJwtConfiguration.profileToken("cashier-ops", "Cashier Ops", "cashier-ops@localhost", true);
    provision(client, owner);
    provision(client, manager);
    provision(client, cashier);
    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "internal-auth-org-001")
        .body(payload("Casa Interna")).retrieve().toEntity(String.class);
    String organizationId = idOf(created.getBody(), "organization");
    String unitId = idOf(created.getBody(), "firstUnit");
    String secondUnit = rootId(client.post().uri("/api/v1/identity/organizations/" + organizationId + "/units")
        .header("Authorization", "Bearer " + owner).header("Content-Type", "application/json")
        .header("Idempotency-Key", "internal-auth-unit-002")
        .body("{\"displayName\":\"Unidade Oculta\",\"city\":\"Santos\",\"timeZone\":\"America/Sao_Paulo\"}")
        .retrieve().body(String.class));
    String managerId = profileId(client, manager);
    String cashierId = profileId(client, cashier);
    assign(client, owner, organizationId, managerId, "MANAGER", unitId, "internal-manager-01");
    assign(client, owner, organizationId, cashierId, "CASHIER", unitId, "internal-cashier-01");

    String service = IdentityTestJwtConfiguration.serviceToken();
    String ownerDecision = client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", owner)
        .header("X-Correlation-Id", "internal-corr-001")
        .header("Content-Type", "application/json")
        .header("X-User-Id", cashierId)
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}")
        .retrieve().body(String.class);
    assertThat(ownerDecision)
        .contains("\"permission\":\"catalog.read\"")
        .contains(organizationId)
        .contains(profileId(client, owner))
        .doesNotContain("@")
        .doesNotContain(service)
        .doesNotContain(owner);

    String managerDecision = client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + unitId + "\",\"permission\":\"catalog.read\"}")
        .retrieve().body(String.class);
    assertThat(managerDecision).contains("catalog.read").contains(unitId);

    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}"),
        403, "BUSINESS_UNIT_NOT_AUTHORIZED");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + secondUnit + "\",\"permission\":\"catalog.read\"}"),
        404, "BUSINESS_UNIT_NOT_FOUND");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", cashier)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + unitId + "\",\"permission\":\"catalog.read\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", owner)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"not.a.permission\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
  }

  @Test
  void gatewayTokenAndMissingActorAreRejected() {
    var client = client();
    String owner = IdentityTestJwtConfiguration.profileToken("owner-deny", "Owner Deny", null, false);
    provision(client, owner);
    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "internal-deny-org-001")
        .body(payload("Casa Negada")).retrieve().toEntity(String.class);
    String organizationId = idOf(created.getBody(), "organization");

    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + owner)
        .header("Brasea-Actor-Token", owner)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + IdentityTestJwtConfiguration.serviceToken("brasea-operations", "openid"))
        .header("Brasea-Actor-Token", owner)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + IdentityTestJwtConfiguration.serviceToken())
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + IdentityTestJwtConfiguration.serviceToken())
        .header("Brasea-Actor-Token", IdentityTestJwtConfiguration.serviceToken())
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"permission\":\"catalog.read\"}"),
        403, "ORGANIZATION_ACCESS_DENIED");
  }

  @Test
  void suspensionIsVisibleOnTheNextDecision() {
    var client = client();
    String owner = IdentityTestJwtConfiguration.profileToken("owner-revoke", "Owner Revoke", "owner-revoke@localhost", true);
    String manager = IdentityTestJwtConfiguration.profileToken("manager-revoke", "Manager Revoke", "manager-revoke@localhost", true);
    provision(client, owner);
    provision(client, manager);
    var created = client.post().uri("/api/v1/identity/organizations").header("Authorization", "Bearer " + owner)
        .header("Content-Type", "application/json").header("Idempotency-Key", "internal-revoke-org-01")
        .body(payload("Casa Revogação")).retrieve().toEntity(String.class);
    String organizationId = idOf(created.getBody(), "organization");
    String unitId = idOf(created.getBody(), "firstUnit");
    String managerId = profileId(client, manager);
    var membership = assign(client, owner, organizationId, managerId, "MANAGER", unitId, "internal-revoke-m01");
    String service = IdentityTestJwtConfiguration.serviceToken();
    assertThat(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + unitId + "\",\"permission\":\"catalog.read\"}")
        .retrieve().body(String.class)).contains("catalog.read");
    client.patch().uri("/api/v1/identity/organizations/" + organizationId + "/members/" + rootId(membership.getBody()))
        .header("Authorization", "Bearer " + owner).header("Content-Type", "application/json").header("If-Match", "\"0\"")
        .body("{\"role\":\"MANAGER\",\"status\":\"SUSPENDED\",\"unitIds\":[\"" + unitId + "\"]}").retrieve().toBodilessEntity();
    assertProblem(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + unitId + "\",\"permission\":\"catalog.read\"}"),
        404, "ORGANIZATION_NOT_FOUND");
    client.patch().uri("/api/v1/identity/organizations/" + organizationId + "/members/" + rootId(membership.getBody()))
        .header("Authorization", "Bearer " + owner).header("Content-Type", "application/json").header("If-Match", "\"1\"")
        .body("{\"role\":\"MANAGER\",\"status\":\"ACTIVE\",\"unitIds\":[\"" + unitId + "\"]}").retrieve().toBodilessEntity();
    assertThat(client.post().uri("/api/v1/identity/internal/authorization")
        .header("Authorization", "Bearer " + service)
        .header("Brasea-Actor-Token", manager)
        .header("Content-Type", "application/json")
        .body("{\"organizationId\":\"" + organizationId + "\",\"unitId\":\"" + unitId + "\",\"permission\":\"catalog.read\"}")
        .retrieve().body(String.class)).contains("catalog.read");
  }

  private RestClient client() {
    return RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
  }

  private static void provision(RestClient client, String token) {
    client.put().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().toBodilessEntity();
  }

  private static org.springframework.http.ResponseEntity<String> assign(
      RestClient client, String token, String organizationId, String profileId, String role, String unitId, String key) {
    return client.post().uri("/api/v1/identity/organizations/" + organizationId + "/members")
        .header("Authorization", "Bearer " + token).header("Content-Type", "application/json").header("Idempotency-Key", key)
        .body("{\"userProfileId\":\"" + profileId + "\",\"role\":\"" + role + "\",\"unitIds\":[\"" + unitId + "\"]}")
        .retrieve().toEntity(String.class);
  }

  private static String profileId(RestClient client, String token) {
    String body = client.get().uri("/api/v1/identity/profiles/me").header("Authorization", "Bearer " + token).retrieve().body(String.class);
    return body.substring(body.indexOf("\"id\":\"") + 6).split("\"")[0];
  }

  private static String payload(String name) {
    return "{\"organization\":{\"displayName\":\"" + name + "\",\"businessType\":\"CAFE\",\"countryCode\":\"BR\",\"defaultCurrency\":\"BRL\"},"
        + "\"firstUnit\":{\"displayName\":\"Unidade Inicial\",\"city\":\"Campinas\",\"timeZone\":\"America/Sao_Paulo\"}}";
  }

  private static String rootId(String body) {
    return body.substring(body.indexOf("\"id\":\"") + 6).split("\"")[0];
  }

  private static String idOf(String body, String objectName) {
    String marker = "\"" + objectName + "\":{\"id\":\"";
    return body.substring(body.indexOf(marker) + marker.length()).split("\"")[0];
  }

  private static void assertProblem(RestClient.RequestBodySpec spec, int status, String code) {
    assertThatThrownBy(() -> spec.retrieve().toBodilessEntity())
        .isInstanceOf(RestClientResponseException.class)
        .satisfies(error -> {
          var response = (RestClientResponseException) error;
          assertThat(response.getStatusCode().value()).isEqualTo(status);
          assertThat(response.getResponseBodyAsString()).contains("\"code\":\"" + code + "\"");
        });
  }
}
