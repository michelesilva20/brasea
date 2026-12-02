package dev.emilabs.brasea.operations.foundation.security;

import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
@EnableWebSecurity
public class OperationsSecurityConfiguration {

  @Bean
  SecurityFilterChain operationsSecurity(HttpSecurity http) throws Exception {
    return http
        .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .oauth2ResourceServer(oauth2 -> oauth2
            .jwt(org.springframework.security.config.Customizer.withDefaults())
            .authenticationEntryPoint(this::unauthorized))
        .authorizeHttpRequests(auth -> auth
            .requestMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness")
            .permitAll()
            .anyRequest()
            .authenticated())
        .exceptionHandling(handler -> handler
            .authenticationEntryPoint(this::unauthorized)
            .accessDeniedHandler((request, response, exception) -> write(
                request, response, 403, "Acesso negado.", "O acesso a este caminho foi recusado.", "ACCESS_DENIED")))
        .build();
  }

  private void unauthorized(HttpServletRequest request, HttpServletResponse response, Exception exception) throws IOException {
    write(request, response, 401, "Autenticação necessária.", "Esta superfície exige um access token do operations-service.", "AUTHENTICATION_REQUIRED");
  }

  private void write(
      HttpServletRequest request, HttpServletResponse response, int status, String title, String detail, String code)
      throws IOException {
    String correlation = response.getHeader(CorrelationIdFilter.HEADER);
    if (correlation == null || correlation.isBlank()) {
      correlation = UUID.randomUUID().toString();
      response.setHeader(CorrelationIdFilter.HEADER, correlation);
    }
    response.setStatus(status);
    response.setCharacterEncoding("UTF-8");
    response.setContentType("application/problem+json");
    response.setHeader("Cache-Control", "no-store");
    response.getWriter().write(ProblemJson.of(title, status, detail, request.getRequestURI(), correlation, code));
  }
}
