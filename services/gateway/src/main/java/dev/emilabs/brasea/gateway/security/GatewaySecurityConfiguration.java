package dev.emilabs.brasea.gateway.security;

import dev.emilabs.brasea.gateway.error.ProblemDetailsWriter;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

@Configuration
public class GatewaySecurityConfiguration {

  @Bean
  SecurityWebFilterChain gatewaySecurity(ServerHttpSecurity http, CorsConfigurationSource corsConfigurationSource) {
    ServerAccessDeniedHandler denied = (exchange, exception) -> ProblemDetailsWriter.write(
        exchange, HttpStatus.FORBIDDEN, "Acesso negado", "O acesso a este caminho foi recusado.", "FORBIDDEN");
    return http
        .csrf(csrf -> csrf.accessDeniedHandler(denied))
        .cors(cors -> cors.configurationSource(corsConfigurationSource))
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .logout(ServerHttpSecurity.LogoutSpec::disable)
        .headers(headers -> headers
            .contentTypeOptions(Customizer.withDefaults())
            .frameOptions(frame -> frame.mode(org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter.Mode.DENY))
            .referrerPolicy(referrer -> referrer.policy(org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy.NO_REFERRER))
            .contentSecurityPolicy(policy -> policy.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
        .authorizeExchange(auth -> auth
            .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
            .pathMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
            .anyExchange().authenticated())
        .exceptionHandling(handler -> handler
            .authenticationEntryPoint((exchange, exception) -> ProblemDetailsWriter.write(
                exchange, HttpStatus.UNAUTHORIZED, "Autenticação necessária", "Esta superfície exige autenticação.", "UNAUTHORIZED"))
            .accessDeniedHandler(denied))
        .build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource() {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(List.of("http://localhost:5173", "http://127.0.0.1:5173"));
    configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "X-Correlation-Id", "X-XSRF-TOKEN"));
    configuration.setAllowCredentials(true);
    configuration.setMaxAge(3600L);
    return exchange -> {
      String path = exchange.getRequest().getPath().pathWithinApplication().value();
      return path.startsWith("/api/") ? configuration : null;
    };
  }
}
