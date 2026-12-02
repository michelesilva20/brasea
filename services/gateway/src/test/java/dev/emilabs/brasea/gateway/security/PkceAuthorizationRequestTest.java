package dev.emilabs.brasea.gateway.security;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.client.registration.ClientRegistration;
import org.springframework.security.oauth2.client.registration.InMemoryReactiveClientRegistrationRepository;
import org.springframework.security.oauth2.core.AuthorizationGrantType;
import org.springframework.security.oauth2.core.ClientAuthenticationMethod;

class PkceAuthorizationRequestTest {

  @Test
  void confidentialClientRequestsS256() {
    ClientRegistration registration = ClientRegistration.withRegistrationId("keycloak")
        .clientId("brasea-gateway")
        .clientSecret("segredo-somente-do-teste")
        .authorizationGrantType(AuthorizationGrantType.AUTHORIZATION_CODE)
        .clientAuthenticationMethod(ClientAuthenticationMethod.CLIENT_SECRET_BASIC)
        .redirectUri("http://localhost:5173/login/oauth2/code/keycloak")
        .scope("openid", "profile")
        .authorizationUri("http://localhost:8180/realms/brasea/protocol/openid-connect/auth")
        .tokenUri("http://localhost:8180/realms/brasea/protocol/openid-connect/token")
        .jwkSetUri("http://localhost:8180/realms/brasea/protocol/openid-connect/certs")
        .issuerUri("http://localhost:8180/realms/brasea")
        .build();
    var request = GatewaySecurityConfiguration.pkceResolver(new InMemoryReactiveClientRegistrationRepository(registration))
        .resolve(MockServerWebExchange.from(MockServerHttpRequest.get("/oauth2/authorization/keycloak").build()))
        .block();
    assertThat(request).isNotNull();
    assertThat(request.getAdditionalParameters()).containsEntry("code_challenge_method", "S256");
    assertThat(request.getAdditionalParameters().get("code_challenge").toString()).isNotBlank();
    assertThat(request.getState()).isNotBlank();
    assertThat(request.getAdditionalParameters()).containsKey("nonce");
    assertThat(request.getAttributes()).doesNotContainValue("segredo-somente-do-teste");
  }
}
