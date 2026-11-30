package dev.emilabs.brasea.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@EnabledIfEnvironmentVariable(named = "BRASEA_GATEWAY_LIVE", matches = "true")
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = "brasea.gateway.identity-base-url=http://127.0.0.1:8081")
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayIdentityLiveIT {

  @Autowired
  private WebTestClient client;

  @Test
  void forwardsTheTechnicalProbeToTheRunningIdentityService() {
    client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .header("X-Correlation-Id", "live-probe-001")
        .exchange()
        .expectStatus().isOk()
        .expectHeader().valueEquals("X-Correlation-Id", "live-probe-001")
        .expectBody().jsonPath("$.status").isEqualTo("UP");
  }
}
