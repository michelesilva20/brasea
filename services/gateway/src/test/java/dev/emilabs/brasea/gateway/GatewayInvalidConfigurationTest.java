package dev.emilabs.brasea.gateway;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

class GatewayInvalidConfigurationTest {

  @Test
  void remoteUpstreamIsRejected() {
    var application = new SpringApplication(GatewayApplication.class);
    assertThatThrownBy(() -> application.run(
            "--spring.profiles.active=test",
            "--server.port=0",
            "--brasea.gateway.identity-base-url=http://example.com"))
        .isInstanceOf(Exception.class)
        .hasStackTraceContaining("loopback");
  }
}
