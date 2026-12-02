package dev.emilabs.brasea.identity.infrastructure.security;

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

/**
 * Chave e emissor exclusivos do perfil de teste. Não participa do runtime local.
 */
@Configuration
@Profile("test")
public class IdentityTestJwtConfiguration {

  public static final String ISSUER = "http://127.0.0.1/realms/brasea-test";
  public static final String AUDIENCE = "brasea-identity";

  private static final RSAKey KEY = generate();
  private static final RSAKey OTHER = generate();

  @Bean
  JwtDecoder testJwtDecoder(@Value("${brasea.identity.audience}") String audience) {
    return IdentityJwtConfiguration.restricted(publicKey(KEY), ISSUER, audience);
  }

  public static String token(String subject, String issuer, List<String> audience, Instant expires, Instant notBefore) {
    return sign(KEY, subject, issuer, audience, expires, notBefore);
  }

  public static String profileToken(String subject, String name, String email, boolean emailVerified) {
    return sign(KEY, subject, ISSUER, java.util.List.of(AUDIENCE), Instant.now().plusSeconds(300), Instant.now(), name, email, emailVerified, "brasea-gateway", null);
  }

  public static String serviceToken() {
    return sign(
        KEY,
        "service-account-brasea-operations",
        ISSUER,
        List.of(AUDIENCE),
        Instant.now().plusSeconds(300),
        Instant.now(),
        null,
        null,
        false,
        "brasea-operations",
        "authorization.decide");
  }

  public static String serviceToken(String azp, String scope) {
    return sign(
        KEY,
        "service-account-" + azp,
        ISSUER,
        List.of(AUDIENCE),
        Instant.now().plusSeconds(300),
        Instant.now(),
        null,
        null,
        false,
        azp,
        scope);
  }

  public static String tokenSignedByAnotherKey(String subject) {
    return sign(OTHER, subject, ISSUER, List.of(AUDIENCE), Instant.now().plusSeconds(300), Instant.now(), null, null, false, "brasea-gateway", null);
  }

  private static String sign(RSAKey key, String subject, String issuer, List<String> audience, Instant expires, Instant notBefore) {
    return sign(key, subject, issuer, audience, expires, notBefore, null, null, false, "brasea-gateway", null);
  }

  private static String sign(
      RSAKey key,
      String subject,
      String issuer,
      List<String> audience,
      Instant expires,
      Instant notBefore,
      String name,
      String email,
      boolean emailVerified,
      String azp,
      String scope) {
    try {
      JWTClaimsSet.Builder claims = new JWTClaimsSet.Builder()
          .issuer(issuer)
          .subject(subject)
          .audience(audience)
          .issueTime(Date.from(Instant.now().minusSeconds(5)))
          .expirationTime(Date.from(expires));
      if (name != null) {
        claims.claim("name", name);
      }
      if (email != null) {
        claims.claim("email", email);
        claims.claim("email_verified", emailVerified);
      }
      if (azp != null) {
        claims.claim("azp", azp);
      }
      if (scope != null) {
        claims.claim("scope", scope);
      }
      if (notBefore != null) {
        claims.notBeforeTime(Date.from(notBefore));
      }
      SignedJWT jwt = new SignedJWT(new JWSHeader.Builder(JWSAlgorithm.RS256).keyID("brasea-test").build(), claims.build());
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
