package dev.emilabs.brasea.operations.foundation.adapter.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import dev.emilabs.brasea.operations.foundation.config.OperationsProperties;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import java.net.http.HttpClient;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class IdentityAuthorizationClientTest {

  private HttpServer server;
  private final AtomicInteger tokens = new AtomicInteger();

  @AfterEach
  void stop() {
    if (server != null) {
      server.stop(0);
    }
  }

  @Test
  void positiveDecisionIsAcceptedOnce() throws Exception {
    UUID organizationId = UUID.randomUUID();
    UUID profileId = UUID.randomUUID();
    start((exchange) -> {
      if (exchange.getRequestURI().getPath().endsWith("/token")) {
        tokens.incrementAndGet();
        byte[] body = "{\"access_token\":\"service-token\",\"expires_in\":120}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
        return;
      }
      byte[] body = ("{\"profileId\":\"" + profileId + "\",\"organizationId\":\"" + organizationId
          + "\",\"unitId\":null,\"permission\":\"catalog.read\",\"catalogVersion\":\"2026.11.30\"}")
          .getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    IdentityAuthorizationClient client = client(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Duration.ofSeconds(2));
    RequestedOperation request = new RequestedOperation(organizationId, null, "catalog.read");
    var first = client.authorize("user-token", request, "corr-live");
    var second = client.authorize("user-token", request, "corr-live");
    assertThat(first.profileId()).isEqualTo(profileId);
    assertThat(second.organizationId()).isEqualTo(organizationId);
    assertThat(tokens.get()).isEqualTo(1);
  }

  @Test
  void refusedConnectionDoesNotAuthorize() {
    IdentityAuthorizationClient client = client(URI.create("http://127.0.0.1:1"), Duration.ofMillis(500));
    assertThatThrownBy(() -> client.authorize("user-token", new RequestedOperation(UUID.randomUUID(), null, "catalog.read"), "corr"))
        .isInstanceOf(AuthorizationFailure.class)
        .extracting("code")
        .isEqualTo("IDENTITY_UNAVAILABLE");
  }

  @Test
  void slowIdentityTimesOutWithoutFallback() throws Exception {
    start((exchange) -> {
      exchange.getRequestBody().readAllBytes();
      if (exchange.getRequestURI().getPath().endsWith("/token")) {
        byte[] body = "{\"access_token\":\"service-token\",\"expires_in\":120}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
        return;
      }
      byte[] body = "{\"title\":\"timeout\"}".getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/problem+json");
      exchange.sendResponseHeaders(504, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    IdentityAuthorizationClient client = client(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Duration.ofSeconds(2));
    assertThatThrownBy(() -> client.authorize("user-token", new RequestedOperation(UUID.randomUUID(), null, "catalog.read"), "corr"))
        .extracting("code")
        .isEqualTo("AUTHORIZATION_TIMEOUT");
    assertThat(IdentityAuthorizationClient.timedOut(new java.net.http.HttpTimeoutException("read timed out"))).isTrue();
    assertThat(IdentityAuthorizationClient.timedOut(new ResourceAccessException("I/O error", new java.net.SocketTimeoutException("Read timed out")))).isTrue();
  }

  @Test
  void invalidAndForeignResponsesStayClosed() throws Exception {
    AtomicInteger decisions = new AtomicInteger();
    start((exchange) -> {
      if (exchange.getRequestURI().getPath().endsWith("/token")) {
        byte[] body = "{\"access_token\":\"service-token\",\"expires_in\":120}".getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(200, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
        return;
      }
      boolean unit = decisions.incrementAndGet() > 1;
      String payload = unit ? "{\"code\":\"BUSINESS_UNIT_NOT_FOUND\"}" : "{\"ok\":true}";
      byte[] body = payload.getBytes(StandardCharsets.UTF_8);
      exchange.getResponseHeaders().add("Content-Type", "application/json");
      exchange.sendResponseHeaders(unit ? 404 : 200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    IdentityAuthorizationClient client = client(URI.create("http://127.0.0.1:" + server.getAddress().getPort()), Duration.ofSeconds(2));
    assertThatThrownBy(() -> client.authorize(
            "user-token", new RequestedOperation(UUID.randomUUID(), null, "catalog.read"), "corr"))
        .extracting("code")
        .isEqualTo("IDENTITY_UNAVAILABLE");
    assertThatThrownBy(() -> client.authorize(
            "user-token", new RequestedOperation(UUID.randomUUID(), UUID.randomUUID(), "catalog.read"), "corr"))
        .extracting("code")
        .isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
  }

  private IdentityAuthorizationClient client(URI identity, Duration timeout) {
    HttpClient httpClient = HttpClient.newBuilder().connectTimeout(timeout).build();
    var factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(timeout);
    RestClient http = RestClient.builder().requestFactory(factory).build();
    URI issuer = server == null ? URI.create("http://127.0.0.1:1") : URI.create("http://127.0.0.1:" + server.getAddress().getPort());
    var properties = new OperationsProperties(
        issuer.toString(), "brasea-operations", identity, "brasea-operations", "test-secret", "authorization.decide", timeout);
    return new IdentityAuthorizationClient(http, new ServiceAccessToken(http, properties), identity);
  }

  private void start(com.sun.net.httpserver.HttpHandler handler) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/", handler);
    server.start();
  }
}
