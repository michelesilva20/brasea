package dev.emilabs.brasea.operations.foundation.security;

import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.SignatureAlgorithm;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtDecoders;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
public class OperationsJwtConfiguration {

  @Bean
  @Profile("!test")
  JwtDecoder keycloakJwtDecoder(
      @Value("${brasea.operations.issuer}") String issuer,
      @Value("${brasea.operations.audience}") String audience) {
    NimbusJwtDecoder decoder = JwtDecoders.fromIssuerLocation(issuer);
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
        org.springframework.security.oauth2.jwt.JwtValidators.createDefaultWithIssuer(issuer),
        audience(audience)));
    return decoder;
  }

  static OAuth2TokenValidator<Jwt> audience(String audience) {
    return token -> {
      List<String> values = token.getAudience();
      if (values != null && values.contains(audience)) {
        return OAuth2TokenValidatorResult.success();
      }
      return OAuth2TokenValidatorResult.failure(new OAuth2Error("invalid_token", "Audiência não autorizada.", null));
    };
  }

  static NimbusJwtDecoder restricted(java.security.interfaces.RSAPublicKey key, String issuer, String audience) {
    NimbusJwtDecoder decoder = NimbusJwtDecoder.withPublicKey(key).signatureAlgorithm(SignatureAlgorithm.RS256).build();
    decoder.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
        org.springframework.security.oauth2.jwt.JwtValidators.createDefaultWithIssuer(issuer),
        audience(audience)));
    return decoder;
  }
}
