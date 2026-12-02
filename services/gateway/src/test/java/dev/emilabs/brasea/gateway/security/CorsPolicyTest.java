package dev.emilabs.brasea.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.DefaultCorsProcessor;

class CorsPolicyTest {

  @Test
  void localFrontendOriginIsAccepted() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
    configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id", "X-XSRF-TOKEN"));
    configuration.setAllowCredentials(true);
    configuration.setMaxAge(3600L);
    MockServerWebExchange exchange = MockServerWebExchange.from(
        MockServerHttpRequest.options("http://127.0.0.1:8080/api/v1/identity/foundation")
            .header(HttpHeaders.ORIGIN, "http://localhost:5173")
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, "GET")
            .build());
    boolean proceed = new DefaultCorsProcessor().process(configuration, exchange);
    assertThat(proceed).isTrue();
    assertThat(exchange.getResponse().getHeaders().getFirst(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN))
        .isEqualTo("http://localhost:5173");
  }

  @Test
  void configuredPublicOriginIsAddedWithoutWildcards() {
    assertThat(GatewaySecurityConfiguration.allowedOrigins("http://localhost:5174"))
        .containsExactly("http://localhost:5173", "http://127.0.0.1:5173", "http://localhost:5174");
    assertThat(GatewaySecurityConfiguration.allowedOrigins("http://localhost:5173"))
        .containsExactly("http://localhost:5173", "http://127.0.0.1:5173");
    assertThat(GatewaySecurityConfiguration.allowedOrigins("https://app.brasea.example/path"))
        .containsExactly("http://localhost:5173", "http://127.0.0.1:5173", "https://app.brasea.example")
        .noneMatch(origin -> origin.contains("*"));
  }
}
