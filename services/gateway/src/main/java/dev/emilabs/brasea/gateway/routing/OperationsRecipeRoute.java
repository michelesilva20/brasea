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
 * Rotas explícitas de fichas técnicas (ENG-017), por método. GET: lista, resumo, ficha,
 * histórico e versão. POST: criar, arquivar, reativar e publicar versão. PATCH: cabeçalho.
 * PUT: rascunho. Não há DELETE: versões publicadas são imutáveis e não há exclusão física.
 * Sem curinga recursivo e sem rota de custo, cardápio ou consumo. TokenRelay leva o access
 * token da sessão; as escritas exigem CSRF, como no catálogo.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsRecipeRoute {

  static final String BASE = "/api/v1/operations/organizations/*/recipes";

  static final List<String> READ_PATHS = List.of(
      BASE,
      BASE + "/summary",
      BASE + "/*",
      BASE + "/*/versions",
      BASE + "/*/versions/*");

  static final List<String> POST_PATHS = List.of(
      BASE,
      BASE + "/*/archive",
      BASE + "/*/restore",
      BASE + "/*/versions");

  static final List<String> PATCH_PATHS = List.of(BASE + "/*");

  static final List<String> PUT_PATHS = List.of(BASE + "/*/draft");

  @Bean
  RouteLocator operationsRecipes(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-recipes-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-recipes-write", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(POST_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-recipes-update", route -> route
            .method(HttpMethod.PATCH)
            .and()
            .path(PATCH_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-recipes-draft", route -> route
            .method(HttpMethod.PUT)
            .and()
            .path(PUT_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
