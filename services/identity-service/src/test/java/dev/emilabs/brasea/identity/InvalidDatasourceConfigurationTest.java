package dev.emilabs.brasea.identity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;

class InvalidDatasourceConfigurationTest {

  @Test
  void contextFailsWhenDatabaseIsUnreachable() {
    var application = new SpringApplication(IdentityServiceApplication.class);
    Throwable thrown = catchThrowable(() -> application.run(
        "--spring.profiles.active=test",
        "--server.port=0",
        "--spring.datasource.url=jdbc:postgresql://127.0.0.1:1/brasea_identity",
        "--spring.datasource.username=invalid",
        "--spring.datasource.password=invalid",
        "--spring.flyway.user=invalid",
        "--spring.flyway.password=invalid",
        "--spring.datasource.hikari.connection-timeout=1000",
        "--spring.datasource.hikari.initialization-fail-timeout=1000",
        "--spring.flyway.connect-retries=0"));

    assertThat(thrown).isNotNull();
    assertThat(thrown).hasStackTraceContaining("127.0.0.1:1");
  }
}
