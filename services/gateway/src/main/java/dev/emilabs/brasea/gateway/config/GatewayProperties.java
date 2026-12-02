package dev.emilabs.brasea.gateway.config;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "brasea.gateway")
public record GatewayProperties(
    @NotNull URI identityBaseUrl,
    @NotNull URI operationsBaseUrl,
    boolean oidcEnabled,
    String publicBaseUrl) {

  public GatewayProperties {
    identityBaseUrl = requireLoopback(identityBaseUrl, "identity-service");
    operationsBaseUrl = requireLoopback(operationsBaseUrl, "operations-service");
    if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
      publicBaseUrl = "http://localhost:5173";
    }
  }

  private static URI requireLoopback(URI uri, String name) {
    if (uri == null || uri.getHost() == null) {
      throw new IllegalArgumentException("O destino do " + name + " é obrigatório.");
    }
    if (uri.getUserInfo() != null) {
      throw new IllegalArgumentException("O destino do " + name + " não aceita credencial na URL.");
    }
    String host = uri.getHost();
    if (!"127.0.0.1".equals(host) && !"localhost".equals(host)) {
      throw new IllegalArgumentException("O destino do " + name + " precisa permanecer no loopback.");
    }
    return uri;
  }
}
