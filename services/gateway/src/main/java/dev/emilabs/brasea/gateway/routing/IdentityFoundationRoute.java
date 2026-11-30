package dev.emilabs.brasea.gateway.routing;

import dev.emilabs.brasea.gateway.config.GatewayProperties;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
public class IdentityFoundationRoute {

  static final String PATH = "/api/v1/identity/foundation";

  @Bean
  RouteLocator gatewayRoutes(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("identity-foundation", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(PATH)
            .filters(filter -> filter.setPath("/actuator/health"))
            .uri(properties.identityBaseUrl()))
        .build();
  }
}
