package dev.emilabs.brasea.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;

import com.sun.net.httpserver.HttpServer;
import java.net.InetSocketAddress;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = {
      "spring.cloud.gateway.server.webflux.httpclient.response-timeout=500ms",
      "spring.cloud.gateway.server.webflux.httpclient.connect-timeout=500"
    })
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayResilienceTest {

  private static HttpServer server;

  @DynamicPropertySource
  static void upstream(DynamicPropertyRegistry registry) throws Exception {
    server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
    server.createContext("/actuator/health", exchange -> {
      try {
        Thread.sleep(2000);
      } catch (InterruptedException exception) {
        Thread.currentThread().interrupt();
      }
      byte[] body = "{\"status\":\"UP\"}".getBytes();
      exchange.sendResponseHeaders(200, body.length);
      exchange.getResponseBody().write(body);
      exchange.close();
    });
    server.start();
    registry.add("brasea.gateway.identity-base-url", () -> "http://127.0.0.1:" + server.getAddress().getPort());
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
  void slowUpstreamTimesOutWithoutLeakingItsAddress() {
    client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .exchange()
        .expectStatus().isEqualTo(504)
        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody()
        .jsonPath("$.code").isEqualTo("TIMEOUT")
        .jsonPath("$.detail").value(detail -> org.assertj.core.api.Assertions.assertThat(String.valueOf(detail)).doesNotContain("127.0.0.1"));
  }
}
