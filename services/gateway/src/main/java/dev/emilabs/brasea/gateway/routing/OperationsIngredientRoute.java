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
 * Rotas explícitas de ingredientes e categorias de ingrediente (ENG-015). Cada método só alcança
 * os caminhos que o operations-service implementa; não há curinga recursivo nem rota de estoque,
 * receita, custo ou fornecedor. TokenRelay leva o access token da sessão; o cookie de sessão e
 * os cabeçalhos reservados (inclusive Brasea-Actor-Token) são removidos antes, como no catálogo.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsIngredientRoute {

  static final String BASE = "/api/v1/operations/organizations/*";

  static final List<String> READ_PATHS = List.of(
      BASE + "/ingredients",
      BASE + "/ingredients/summary",
      BASE + "/ingredients/*",
      BASE + "/ingredient-categories",
      BASE + "/ingredient-categories/*");

  static final List<String> CREATE_AND_LIFECYCLE_PATHS = List.of(
      BASE + "/ingredients",
      BASE + "/ingredients/*/archive",
      BASE + "/ingredients/*/reactivate",
      BASE + "/ingredient-categories",
      BASE + "/ingredient-categories/*/archive",
      BASE + "/ingredient-categories/*/reactivate");

  static final List<String> UPDATE_PATHS = List.of(
      BASE + "/ingredients/*",
      BASE + "/ingredient-categories/*");

  @Bean
  RouteLocator operationsIngredients(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-ingredients-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-ingredients-create", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(CREATE_AND_LIFECYCLE_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-ingredients-update", route -> route
            .method(HttpMethod.PATCH)
            .and()
            .path(UPDATE_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
