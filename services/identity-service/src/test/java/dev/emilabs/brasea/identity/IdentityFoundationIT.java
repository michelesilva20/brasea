package dev.emilabs.brasea.identity;

import static org.assertj.core.api.Assertions.assertThat;

import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@Testcontainers(disabledWithoutDocker = true)
class IdentityFoundationIT {

  @Container
  static final PostgreSQLContainer<?> postgres = new PostgreSQLContainer<>("postgres:18.7");

  @DynamicPropertySource
  static void datasource(DynamicPropertyRegistry registry) {
    registry.add("spring.datasource.url", postgres::getJdbcUrl);
    registry.add("spring.datasource.username", postgres::getUsername);
    registry.add("spring.datasource.password", postgres::getPassword);
  }

  @LocalServerPort
  private int port;

  @Autowired
  private JdbcTemplate jdbc;

  @Autowired
  private Flyway flyway;

  @Test
  void migrationRunsOnceAndHealthReportsDatabase() {
    Integer applied = jdbc.queryForObject(
        "select count(*) from identity.flyway_schema_history where version = '1' and success = true",
        Integer.class);
    assertThat(applied).isEqualTo(1);

    var second = flyway.migrate();
    assertThat(second.migrationsExecuted).isZero();

    var client = RestClient.builder().baseUrl("http://127.0.0.1:" + port).build();
    var health = client.get().uri("/actuator/health").retrieve().toEntity(String.class);
    assertThat(health.getStatusCode().value()).isEqualTo(200);
    assertThat(health.getBody()).contains("\"status\":\"UP\"");
    assertThat(health.getHeaders().getFirst("X-Correlation-Id")).isNotBlank();

    var readiness = client.get().uri("/actuator/health/readiness").retrieve().body(String.class);
    var liveness = client.get().uri("/actuator/health/liveness").retrieve().body(String.class);
    assertThat(readiness).contains("\"status\":\"UP\"");
    assertThat(liveness).contains("\"status\":\"UP\"");
  }
}
