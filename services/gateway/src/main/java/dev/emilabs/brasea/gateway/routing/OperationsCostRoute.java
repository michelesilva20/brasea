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
 * Rotas explícitas de custo (ENG-018), por método. GET: custos dos ingredientes, resumo,
 * histórico, custo das fichas e, desde a ENG-019, custo dos itens do cardápio. POST: registrar um custo. Não há PUT, PATCH nem DELETE: o
 * histórico é imutável. Sem curinga recursivo. TokenRelay leva o access token da sessão; a
 * escrita exige CSRF, como no catálogo.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsCostRoute {

  private static final String ORGANIZATION = "/api/v1/operations/organizations/*";

  static final List<String> READ_PATHS = List.of(
      ORGANIZATION + "/ingredient-costs",
      ORGANIZATION + "/ingredient-costs/summary",
      ORGANIZATION + "/ingredient-costs/*/entries",
      ORGANIZATION + "/recipe-costs",
      ORGANIZATION + "/recipe-costs/*",
      ORGANIZATION + "/menu-item-costs");

  static final List<String> POST_PATHS = List.of(ORGANIZATION + "/ingredient-costs/*/entries");

  @Bean
  RouteLocator operationsCosts(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-costs-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-costs-write", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(POST_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
