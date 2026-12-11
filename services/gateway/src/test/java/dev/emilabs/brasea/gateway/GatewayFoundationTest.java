package dev.emilabs.brasea.gateway;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.MOCK)
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayFoundationTest {


  private static final Set<String> SEEN = ConcurrentHashMap.newKeySet();
  private static final Set<String> RESERVED_SEEN = ConcurrentHashMap.newKeySet();
  private static final AtomicInteger HITS = new AtomicInteger();
  private static HttpServer server;

  @DynamicPropertySource
  static void upstream(DynamicPropertyRegistry registry) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/actuator/health", exchange -> {
      HITS.incrementAndGet();
      String correlation = exchange.getRequestHeaders().getFirst("X-Correlation-Id");
      if (correlation != null) {
        SEEN.add(correlation);
      }
      if (exchange.getRequestHeaders().getFirst("X-User-Id") != null
          || exchange.getRequestHeaders().getFirst("Authorization") != null
          || exchange.getRequestHeaders().getFirst("Brasea-Actor-Token") != null
          || exchange.getRequestHeaders().getFirst("Cookie") != null) {
        RESERVED_SEEN.add("present");
      }
      byte[] body = "{\"status\":\"UP\"}".getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    registry.add("brasea.gateway.identity-base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
    registry.add("brasea.gateway.operations-base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
  }

  @AfterAll
  static void stop() {
    if (server != null) {
      server.stop(0);
    }
  }

  @Autowired
  private WebTestClient client;

  @Test
  void healthProbesArePublic() {
    client.get().uri("/actuator/health").exchange().expectStatus().isOk().expectBody().jsonPath("$.status").isEqualTo("UP");
    client.get().uri("/actuator/health/liveness").exchange().expectStatus().isOk();
    client.get().uri("/actuator/health/readiness").exchange().expectStatus().isOk();
  }

  @Test
  void anonymousApiIsDeniedAndUnknownRouteIsNotForwarded() {
    int before = HITS.get();
    client.get().uri("/api/v1/operations/orders")
        .exchange()
        .expectStatus().isUnauthorized()
        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody().jsonPath("$.code").isEqualTo("UNAUTHORIZED");
    assertThat(HITS.get()).isEqualTo(before);
  }

  @Test
  void authenticatedRouteReachesOnlyTheAllowlistedUpstream() {
    int before = HITS.get();
    client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .header("X-Correlation-Id", "gateway-route-001")
        .header("X-User-Id", "from-browser")
        .header(HttpHeaders.AUTHORIZATION, "Bearer not-a-brasea-token")
        .header("Brasea-Actor-Token", "forged-actor-token-from-browser")
        .header(HttpHeaders.COOKIE, "BRASEA_SESSION=browser-session")
        .exchange()
        .expectStatus().isOk()
        .expectHeader().valueEquals("X-Correlation-Id", "gateway-route-001")
        .expectBody().jsonPath("$.status").isEqualTo("UP");
    client.mutateWith(mockUser("probe")).get().uri("/api/v1/operations/orders")
        .exchange()
        .expectStatus().isNotFound()
        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody().jsonPath("$.code").isEqualTo("NOT_FOUND");
    assertThat(HITS.get()).isEqualTo(before + 1);
    assertThat(RESERVED_SEEN).isEmpty();
    assertThat(SEEN).contains("gateway-route-001");
  }

  @Test
  void correlationIsGeneratedValidatedAndIsolated() {
    var generated = client.get().uri("/actuator/health").exchange().returnResult(String.class);
    String created = generated.getResponseHeaders().getFirst("X-Correlation-Id");
    assertThat(created).matches("[0-9a-f-]{36}");

    client.get().uri("/actuator/health").header("X-Correlation-Id", "bad id").exchange()
        .expectHeader().value("X-Correlation-Id", value -> assertThat(value).isNotEqualTo("bad id").matches("[0-9a-f-]{36}"));
    client.get().uri("/actuator/health").header("X-Correlation-Id", "a".repeat(65)).exchange()
        .expectHeader().value("X-Correlation-Id", value -> assertThat(value).matches("[0-9a-f-]{36}"));

    var first = client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .header("X-Correlation-Id", "concurrent-a").exchange().returnResult(String.class);
    var second = client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .header("X-Correlation-Id", "concurrent-b").exchange().returnResult(String.class);
    assertThat(first.getResponseHeaders().getFirst("X-Correlation-Id")).isEqualTo("concurrent-a");
    assertThat(second.getResponseHeaders().getFirst("X-Correlation-Id")).isEqualTo("concurrent-b");
    assertThat(SEEN).contains("concurrent-a", "concurrent-b");
  }

  @Test
  void corsAllowsTheLocalFrontendAndRejectsOtherOrigins() {
    WebTestClient browser = client.mutate().baseUrl("http://127.0.0.1:8080").build();
    browser.options().uri("/api/v1/identity/foundation")
        .header(HttpHeaders.ORIGIN, "http://localhost:5173")
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
        .exchange()
        .expectHeader().valueEquals(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:5173");
    browser.options().uri("/api/v1/identity/foundation")
        .header(HttpHeaders.ORIGIN, "https://evil.example")
        .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
        .exchange()
        .expectHeader().doesNotExist(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN);
  }

  @Test
  void anonymousSessionDoesNotInventAnIdentity() {
    client.get().uri("/api/v1/auth/session")
        .exchange()
        .expectStatus().isOk()
        .expectHeader().valueMatches(HttpHeaders.CACHE_CONTROL, ".*no-store.*")
        .expectBody()
        .jsonPath("$.authenticated").isEqualTo(false)
        .jsonPath("$.subject").doesNotExist()
        .jsonPath("$.access_token").doesNotExist()
        .jsonPath("$.id_token").doesNotExist();
  }

  @Test
  void authenticatedSessionExposesOnlyThePrincipal() {
    client.mutateWith(mockUser("subject-dev")).get().uri("/api/v1/auth/session")
        .exchange()
        .expectStatus().isOk()
        .expectBody()
        .jsonPath("$.authenticated").isEqualTo(true)
        .jsonPath("$.subject").isEqualTo("subject-dev")
        .jsonPath("$.access_token").doesNotExist();
  }

  @Test
  void mutableRequestsWithoutCsrfAreRejected() {
    client.post().uri("/api/v1/auth/logout")
        .exchange()
        .expectStatus().isForbidden()
        .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
    client.post().uri("/api/v1/auth/logout")
        .cookie("XSRF-TOKEN", "token-a")
        .header("X-XSRF-TOKEN", "token-b")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).put().uri("/api/v1/identity/profiles/me")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post().uri("/api/v1/identity/organizations")
        .exchange()
        .expectStatus().isForbidden();
    int before = HITS.get();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/products")
        .header("Idempotency-Key", "gateway-csrf-check-0001")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).patch()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/products/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/ingredients")
        .header("Idempotency-Key", "gateway-csrf-check-0002")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).patch()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/ingredients/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/ingredient-categories/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4/archive")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/inventory/movements?unitId=0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("Idempotency-Key", "gateway-csrf-check-0003")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/inventory/movements/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4/reverse?unitId=0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("Idempotency-Key", "gateway-csrf-check-0004")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/recipes")
        .header("Idempotency-Key", "gateway-csrf-check-0005")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).put()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/recipes/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4/draft")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).patch()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/recipes/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/recipes/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4/versions")
        .header("Idempotency-Key", "gateway-csrf-check-0006")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).post()
        .uri("/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/ingredient-costs/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4/entries")
        .header("Idempotency-Key", "gateway-csrf-check-0007")
        .exchange()
        .expectStatus().isForbidden();
    String menu = "/api/v1/operations/organizations/6f1c2f9e-4c55-4a4d-9d43-0b5b1a2f3c11/units/3a7d1c2b-9e8f-4a6b-8c1d-2e3f4a5b6c7d/menu";
    client.mutateWith(mockUser("probe")).post().uri(menu + "/items")
        .header("Idempotency-Key", "gateway-csrf-check-0008")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).patch().uri(menu + "/items/0b6d1d7a-2a38-4f9e-9b0b-3e2f57a9c8d4")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    client.mutateWith(mockUser("probe")).put().uri(menu + "/order")
        .header("If-Match", "\"0\"")
        .exchange()
        .expectStatus().isForbidden();
    assertThat(HITS.get()).isEqualTo(before);
  }

  @Test
  void methodOutsideTheRouteIsRejectedForAnAuthenticatedCaller() {
    client.mutateWith(mockUser("probe")).post().uri("/api/v1/identity/foundation")
        .exchange()
        .expectStatus().isForbidden()
        .expectHeader().contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody().jsonPath("$.code").isEqualTo("FORBIDDEN");
  }
}
