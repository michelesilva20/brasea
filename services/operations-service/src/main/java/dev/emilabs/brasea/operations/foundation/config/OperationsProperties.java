package dev.emilabs.brasea.operations.foundation.config;

import java.net.URI;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "brasea.operations")
public record OperationsProperties(
    String issuer,
    String audience,
    URI identityBaseUrl,
    String clientId,
    String clientSecret,
    String authorizationScope,
    Duration identityTimeout) {

  public OperationsProperties {
    if (issuer == null || issuer.isBlank() || audience == null || audience.isBlank()) {
      throw new IllegalArgumentException("Emissor e audiência do operations-service são obrigatórios.");
    }
    if (identityBaseUrl == null || identityBaseUrl.getHost() == null || identityBaseUrl.getUserInfo() != null) {
      throw new IllegalArgumentException("O destino do identity-service é obrigatório e não aceita credencial na URL.");
    }
    String host = identityBaseUrl.getHost();
    if (!"127.0.0.1".equals(host) && !"localhost".equals(host)) {
      throw new IllegalArgumentException("O destino do identity-service precisa permanecer no loopback.");
    }
    if (clientId == null || clientId.isBlank() || authorizationScope == null || authorizationScope.isBlank()) {
      throw new IllegalArgumentException("O cliente e o escopo de autorização são obrigatórios.");
    }
    if (identityTimeout == null || identityTimeout.isNegative() || identityTimeout.isZero() || identityTimeout.toMillis() > 5000) {
      throw new IllegalArgumentException("O tempo de autorização precisa ficar entre 1 ms e 5 s.");
    }
    if (clientSecret == null) {
      clientSecret = "";
    }
  }
}
