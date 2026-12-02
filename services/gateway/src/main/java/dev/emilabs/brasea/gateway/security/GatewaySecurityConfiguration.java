package dev.emilabs.brasea.gateway.security;

import dev.emilabs.brasea.gateway.config.GatewayProperties;
import dev.emilabs.brasea.gateway.error.ProblemDetailsWriter;
import java.net.URI;
import java.util.List;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.client.oidc.web.server.logout.OidcClientInitiatedServerLogoutSuccessHandler;
import org.springframework.security.oauth2.client.registration.ReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.client.web.OAuth2AuthorizationRequestCustomizers;
import org.springframework.security.oauth2.client.web.server.DefaultServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.oauth2.client.web.server.ServerOAuth2AuthorizationRequestResolver;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.RedirectServerAuthenticationSuccessHandler;
import org.springframework.security.web.server.authentication.logout.RedirectServerLogoutSuccessHandler;
import org.springframework.security.web.server.authentication.logout.ServerLogoutSuccessHandler;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.security.web.server.csrf.CsrfToken;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestAttributeHandler;
import org.springframework.security.web.server.csrf.ServerCsrfTokenRequestHandler;
import org.springframework.security.web.server.header.ReferrerPolicyServerHttpHeadersWriter;
import org.springframework.security.web.server.header.XFrameOptionsServerHttpHeadersWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@Configuration
public class GatewaySecurityConfiguration {

  @Bean
  SecurityWebFilterChain gatewaySecurity(
      ServerHttpSecurity http,
      CorsConfigurationSource corsConfigurationSource,
      GatewayProperties properties,
      ObjectProvider<ReactiveClientRegistrationRepository> clients) {
    ServerAccessDeniedHandler denied = (exchange, exception) -> ProblemDetailsWriter.write(
        exchange, HttpStatus.FORBIDDEN, "Acesso negado", "O acesso a este caminho foi recusado.", "FORBIDDEN");
    http
        .csrf(csrf -> csrf
            .csrfTokenRepository(org.springframework.security.web.server.csrf.CookieServerCsrfTokenRepository.withHttpOnlyFalse())
            .csrfTokenRequestHandler(spaCsrfHandler())
            .accessDeniedHandler(denied))
        .cors(cors -> cors.configurationSource(corsConfigurationSource))
        .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
        .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
        .headers(headers -> headers
            .contentTypeOptions(Customizer.withDefaults())
            .frameOptions(frame -> frame.mode(XFrameOptionsServerHttpHeadersWriter.Mode.DENY))
            .referrerPolicy(referrer -> referrer.policy(ReferrerPolicyServerHttpHeadersWriter.ReferrerPolicy.NO_REFERRER))
            .contentSecurityPolicy(policy -> policy.policyDirectives("default-src 'none'; frame-ancestors 'none'")))
        .authorizeExchange(auth -> auth
            .pathMatchers(HttpMethod.GET, "/actuator/health", "/actuator/health/liveness", "/actuator/health/readiness").permitAll()
            .pathMatchers(HttpMethod.GET, "/api/v1/auth/session").permitAll()
            .pathMatchers("/oauth2/**", "/login/oauth2/**").permitAll()
            .pathMatchers(HttpMethod.OPTIONS, "/api/**").permitAll()
            .anyExchange().authenticated())
        .exceptionHandling(handler -> handler
            .authenticationEntryPoint((exchange, exception) -> ProblemDetailsWriter.write(
                exchange, HttpStatus.UNAUTHORIZED, "Autenticação necessária", "Esta superfície exige autenticação.", "UNAUTHORIZED"))
            .accessDeniedHandler(denied))
        .logout(logout -> logout
            .logoutUrl("/api/v1/auth/logout")
            .logoutSuccessHandler(logoutSuccess(properties, clients)));
    if (properties.oidcEnabled()) {
      ReactiveClientRegistrationRepository registrations = clients.getIfAvailable();
      if (registrations == null) {
        throw new IllegalStateException("OIDC habilitado sem o cliente confidencial do gateway.");
      }
      http.oauth2Login(oauth -> oauth
          .authorizationRequestResolver(pkceResolver(registrations))
          .authenticationSuccessHandler(rotateSession(properties.publicBaseUrl() + "/app"))
          .authenticationFailureHandler((exchange, exception) -> redirect(exchange, properties.publicBaseUrl() + "/login?error=authentication")));
    }
    return http.build();
  }

  @Bean
  CorsConfigurationSource corsConfigurationSource(GatewayProperties properties) {
    CorsConfiguration configuration = new CorsConfiguration();
    configuration.setAllowedOrigins(allowedOrigins(properties.publicBaseUrl()));
    configuration.setAllowedMethods(List.of("GET", "HEAD", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    configuration.setAllowedHeaders(List.of(
        "Authorization", "Content-Type", "X-Correlation-Id", "X-XSRF-TOKEN", "If-Match", "Idempotency-Key"));
    configuration.setExposedHeaders(List.of("ETag", "X-Correlation-Id", "Idempotent-Replayed"));
    configuration.setAllowCredentials(true);
    configuration.setMaxAge(3600L);
    return exchange -> {
      String path = exchange.getRequest().getPath().pathWithinApplication().value();
      return path.startsWith("/api/") ? configuration : null;
    };
  }

  /**
   * Origens do frontend local mais a origem pública configurada (a mesma usada no login e no
   * logout). Nenhum curinga: só a própria origem da aplicação.
   */
  static List<String> allowedOrigins(String publicBaseUrl) {
    java.util.LinkedHashSet<String> origins = new java.util.LinkedHashSet<>(
        List.of("http://localhost:5173", "http://127.0.0.1:5173"));
    URI uri = URI.create(publicBaseUrl);
    if (uri.getScheme() != null && uri.getHost() != null && uri.getUserInfo() == null) {
      origins.add(uri.getScheme() + "://" + uri.getHost() + (uri.getPort() > 0 ? ":" + uri.getPort() : ""));
    }
    return List.copyOf(origins);
  }

  static ServerOAuth2AuthorizationRequestResolver pkceResolver(ReactiveClientRegistrationRepository clients) {
    DefaultServerOAuth2AuthorizationRequestResolver resolver = new DefaultServerOAuth2AuthorizationRequestResolver(clients);
    resolver.setAuthorizationRequestCustomizer(OAuth2AuthorizationRequestCustomizers.withPkce());
    return resolver;
  }

  private static ServerLogoutSuccessHandler logoutSuccess(
      GatewayProperties properties, ObjectProvider<ReactiveClientRegistrationRepository> clients) {
    if (properties.oidcEnabled() && clients.getIfAvailable() != null) {
      OidcClientInitiatedServerLogoutSuccessHandler handler =
          new OidcClientInitiatedServerLogoutSuccessHandler(clients.getIfAvailable());
      handler.setPostLogoutRedirectUri(properties.publicBaseUrl() + "/login");
      return handler;
    }
    RedirectServerLogoutSuccessHandler local = new RedirectServerLogoutSuccessHandler();
    local.setLogoutSuccessUrl(URI.create(properties.publicBaseUrl() + "/login"));
    return local;
  }

  private static org.springframework.security.web.server.authentication.ServerAuthenticationSuccessHandler rotateSession(String target) {
    RedirectServerAuthenticationSuccessHandler redirect = new RedirectServerAuthenticationSuccessHandler(target);
    return (exchange, authentication) -> exchange.getExchange().getSession()
        .flatMap(session -> session.changeSessionId())
        .then(redirect.onAuthenticationSuccess(exchange, authentication));
  }

  private static Mono<Void> redirect(org.springframework.security.web.server.WebFilterExchange exchange, String target) {
    exchange.getExchange().getResponse().setStatusCode(HttpStatus.FOUND);
    exchange.getExchange().getResponse().getHeaders().setLocation(URI.create(target));
    return exchange.getExchange().getResponse().setComplete();
  }

  private static ServerCsrfTokenRequestHandler spaCsrfHandler() {
    ServerCsrfTokenRequestAttributeHandler delegate = new ServerCsrfTokenRequestAttributeHandler();
    return new ServerCsrfTokenRequestHandler() {
      @Override
      public void handle(ServerWebExchange exchange, Mono<CsrfToken> csrfToken) {
        Mono<CsrfToken> cached = csrfToken.cache();
        cached.subscribe();
        delegate.handle(exchange, cached);
      }

      @Override
      public Mono<String> resolveCsrfTokenValue(ServerWebExchange exchange, CsrfToken csrfToken) {
        String header = exchange.getRequest().getHeaders().getFirst(csrfToken.getHeaderName());
        if (header != null && !header.isBlank()) {
          return Mono.just(header);
        }
        return exchange.getFormData().flatMap(data -> {
          String parameter = data.getFirst(csrfToken.getParameterName());
          return parameter == null || parameter.isBlank() ? Mono.empty() : Mono.just(parameter);
        });
      }
    };
  }
}
