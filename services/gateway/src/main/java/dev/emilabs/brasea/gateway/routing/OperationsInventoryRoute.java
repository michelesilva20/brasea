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
 * Rotas explícitas de estoque (ENG-016). GET: saldos, saldo de um ingrediente, resumo e
 * histórico. POST: registrar movimentação e estornar. Não há PATCH nem DELETE: o livro é
 * imutável. Sem curinga recursivo e sem rota de custo, lote, transferência, reserva ou
 * consumo. TokenRelay leva o access token da sessão; POST exige CSRF, como no catálogo.
 */
@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class OperationsInventoryRoute {

  static final String BASE = "/api/v1/operations/organizations/*/inventory";

  static final List<String> READ_PATHS = List.of(
      BASE + "/balances",
      BASE + "/balances/*",
      BASE + "/summary",
      BASE + "/movements");

  static final List<String> MOVEMENT_PATHS = List.of(
      BASE + "/movements",
      BASE + "/movements/*/reverse");

  @Bean
  RouteLocator operationsInventory(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("operations-inventory-read", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(READ_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .route("operations-inventory-movements", route -> route
            .method(HttpMethod.POST)
            .and()
            .path(MOVEMENT_PATHS.toArray(String[]::new))
            .filters(filter -> filter.tokenRelay())
            .uri(properties.operationsBaseUrl()))
        .build();
  }
}
