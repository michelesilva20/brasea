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
            "--brasea.gateway.identity-base-url=http://example.com",
            "--brasea.gateway.operations-base-url=http://127.0.0.1:8082"))
        .isInstanceOf(Exception.class)
        .hasStackTraceContaining("loopback");
  }

  @Test
  void remoteOperationsUpstreamIsRejected() {
    var application = new SpringApplication(GatewayApplication.class);
    assertThatThrownBy(() -> application.run(
            "--spring.profiles.active=test",
            "--server.port=0",
            "--brasea.gateway.identity-base-url=http://127.0.0.1:8081",
            "--brasea.gateway.operations-base-url=http://example.com"))
        .isInstanceOf(Exception.class)
        .hasStackTraceContaining("loopback");
  }
}
