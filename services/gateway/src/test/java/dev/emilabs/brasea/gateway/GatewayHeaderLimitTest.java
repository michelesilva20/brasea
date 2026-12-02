package dev.emilabs.brasea.gateway;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = "server.max-http-request-header-size=512B")
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayHeaderLimitTest {

  @Autowired
  private WebTestClient client;

  @Test
  void oversizedHeaderIsRejected() {
    client.get().uri("/actuator/health")
        .header("X-Oversized", "x".repeat(800))
        .exchange()
        .expectStatus().is4xxClientError();
  }
}
