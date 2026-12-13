package dev.emilabs.brasea.gateway.routing;

import dev.emilabs.brasea.gateway.config.GatewayProperties;
import java.util.List;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

/**
 * Rotas explícitas do cardápio por unidade (ENG-019), por método. GET: cardápio, resumo,
 * candidatos e presença do produto nas unidades. POST: incluir, pausar, reativar e retirar.
 * PATCH: preço da unidade. PUT: ordem. Não há DELETE (remoção lógica). Sem curinga recursivo.
 * TokenRelay leva o access token da sessão; as escritas exigem CSRF, como no catálogo.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsMenuRoute {

  private static final String ORGANIZATION = "/api/v1/operations/organizations/*";
  private static final String MENU = ORGANIZATION + "/units/*/menu";

  static final List<String> READ_PATHS = List.of(
      MENU,
      MENU + "/summary",
      MENU + "/candidates",
      ORGANIZATION + "/menu-placements");

  static final List<String> POST_PATHS = List.of(
      MENU + "/items",
      MENU + "/items/*/pause",
      MENU + "/items/*/resume",
      MENU + "/items/*/remove");

  static final List<String> PATCH_PATHS = List.of(MENU + "/items/*");

  static final List<String> PUT_PATHS = List.of(MENU + "/order");

  @Bean
  RouteLocator operationsMenu(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-menu-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-menu-write", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(POST_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-menu-price", route -> route
            .method(HttpMethod.PATCH)
            .and()
            .path(PATCH_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-menu-order", route -> route
            .method(HttpMethod.PUT)
            .and()
            .path(PUT_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
