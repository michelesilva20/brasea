package dev.emilabs.brasea.operations.foundation.security;

import com.nimbusds.jose.JWSAlgorithm;
import com.nimbusds.jose.JWSHeader;
import com.nimbusds.jose.crypto.RSASSASigner;
import com.nimbusds.jose.jwk.RSAKey;
import com.nimbusds.jose.jwk.gen.RSAKeyGenerator;
import com.nimbusds.jwt.JWTClaimsSet;
import com.nimbusds.jwt.SignedJWT;
import java.security.interfaces.RSAPublicKey;
import java.time.Instant;
import java.util.Date;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.security.oauth2.jwt.JwtDecoder;

@Configuration
@Profile("test")
public class OperationsTestJwtConfiguration {

  public static final String ISSUER = "http://127.0.0.1/realms/brasea-test";
  public static final String AUDIENCE = "brasea-operations";

  private static final RSAKey KEY = generate();
  private static final RSAKey OTHER = generate();

  @Bean
  JwtDecoder testJwtDecoder(@Value("${brasea.operations.audience}") String audience) {
    return OperationsJwtConfiguration.restricted(publicKey(KEY), ISSUER, audience);
  }

  public static String token(String subject, List<String> audience, Instant expires) {
    return sign(KEY, subject, ISSUER, audience, expires, Instant.now());
  }

  public static String token(String subject, String issuer, List<String> audience, Instant expires, Instant notBefore) {
    return sign(KEY, subject, issuer, audience, expires, notBefore);
  }

  public static String tokenSignedByAnotherKey(String subject) {
    return sign(OTHER, subject, ISSUER, List.of(AUDIENCE), Instant.now().plusSeconds(300), Instant.now());
  }

  private static String sign(RSAKey key, String subject, String issuer, List<String> audience, Instant expires, Instant notBefore) {
    try {
      JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
          .issuer(issuer)
          .subject(subject)
          .audience(audience)
          .issueTime(Date.from(Instant.now().minusSeconds(5)))
          .expirationTime(Date.from(expires));
      if (notBefore != null) {
        claims.notBeforeTime(Date.from(notBefore));
      }
      SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("brasea-operations-test").build(), claims.build());
      jwt.sign(new RSASSASigner(key));
      return jwt.serialize();
    } catch (Exception exception) {
      throw new IllegalStateException("Falha ao assinar o token de teste.", exception);
    }
  }

  private static RSAPublicKey publicKey(RSAKey key) {
    try {
      return key.toRSAPublicKey();
    } catch (Exception exception) {
      throw new IllegalStateException("Falha ao ler a chave pública de teste.", exception);
    }
  }

  private static RSAKey generate() {
    try {
      return new RSAKeyGenerator(2048).generate();
    } catch (Exception exception) {
      throw new IllegalStateException("Falha ao gerar a chave de teste.", exception);
    }
  }
}
