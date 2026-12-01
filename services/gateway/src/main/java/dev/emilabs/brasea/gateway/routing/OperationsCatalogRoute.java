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
 * Rotas explícitas do catálogo (ENG-014). Cada método só alcança os caminhos que o
 * operations-service implementa. TokenRelay leva o access token da sessão; o cookie de
 * sessão e os cabeçalhos reservados (inclusive Brasea-Actor-Token) são removidos antes.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsCatalogRoute {

  static final String BASE = "/api/v1/operations/organizations/*";

  static final List<String> READ_PATHS = List.of(
      BASE + "/products",
      BASE + "/products/*",
      BASE + "/categories",
      BASE + "/categories/*",
      BASE + "/catalog/summary");

  static final List<String> CREATE_AND_LIFECYCLE_PATHS = List.of(
      BASE + "/products",
      BASE + "/products/*/archive",
      BASE + "/products/*/reactivate",
      BASE + "/categories",
      BASE + "/categories/*/archive",
      BASE + "/categories/*/reactivate");

  static final List<String> UPDATE_PATHS = List.of(
      BASE + "/products/*",
      BASE + "/categories/*");

  @Bean
  RouteLocator operationsCatalog(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-catalog-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-catalog-create", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(CREATE_AND_LIFECYCLE_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-catalog-update", route -> route
            .method(HttpMethod.PATCH)
            .and()
            .path(UPDATE_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
