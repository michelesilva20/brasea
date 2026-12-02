package dev.emilabs.brasea.gateway.routing;

import dev.emilabs.brasea.gateway.config.GatewayProperties;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.gateway.route.RouteLocator;
import org.springframework.cloud.gateway.route.builder.RouteLocatorBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;

@Configuration
@ConditionalOnProperty(prefix = "brasea.gateway", name = "oidc-enabled", havingValue = "true")
public class IdentityWhoAmIRoute {

  static final String PATH = "/api/v1/identity/whoami";

  @Bean
  RouteLocator identityWhoAmI(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("identity-whoami", route -> route
            .method(HttpMethod.GET)
            .and()
            .path(PATH)
            .filters(filter -> filter.tokenRelay())
            .uri(properties.identityBaseUrl()))
        .build();
  }
}
