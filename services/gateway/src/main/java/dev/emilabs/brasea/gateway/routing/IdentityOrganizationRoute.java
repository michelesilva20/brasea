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
public class IdentityOrganizationRoute {

  @Bean
  RouteLocator identityOrganizations(RouteLocatorBuilder builder, GatewayProperties properties) {
    return builder.routes()
        .route("identity-organizations", route -> route
            .method(HttpMethod.GET, HttpMethod.POST, HttpMethod.PATCH)
            .and()
            .path(
                "/api/v1/identity/organizations",
                "/api/v1/identity/organizations/*",
                "/api/v1/identity/organizations/*/context",
                "/api/v1/identity/organizations/*/members",
                "/api/v1/identity/organizations/*/members/*",
                "/api/v1/identity/organizations/*/units",
                "/api/v1/identity/organizations/*/units/*",
                "/api/v1/identity/organizations/*/units/*/context")
            .filters(filter -> filter.tokenRelay())
            .uri(properties.identityBaseUrl()))
        .build();
  }
}
