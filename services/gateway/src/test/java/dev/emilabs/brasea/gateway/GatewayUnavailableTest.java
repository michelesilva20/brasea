package dev.emilabs.brasea.gateway;

import static org.springframework.security.test.web.reactive.server.SecurityMockServerConfigurers.mockUser;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.reactive.server.WebTestClient;

@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.MOCK,
    properties = {
      "brasea.gateway.identity-base-url=http://127.0.0.1:1",
      "spring.cloud.gateway.server.webflux.httpclient.connect-timeout=500",
      "spring.cloud.gateway.server.webflux.httpclient.response-timeout=1s"
    })
@AutoConfigureWebTestClient
@ActiveProfiles("test")
class GatewayUnavailableTest {

  @Autowired
  private WebTestClient client;

  @Test
  void refusedConnectionBecomesServiceUnavailable() {
    client.mutateWith(mockUser("probe")).get().uri("/api/v1/identity/foundation")
        .exchange()
        .expectStatus().isEqualTo(503)
        .expectHeader().contentType(MediaType.APPLICATION_PROBLEM_JSON)
        .expectBody()
        .jsonPath("$.code").isEqualTo("SERVICE_UNAVAILABLE")
        .jsonPath("$.detail").value(detail -> org.assertj.core.api.Assertions.assertThat(String.valueOf(detail)).doesNotContain("password"));
  }
}
