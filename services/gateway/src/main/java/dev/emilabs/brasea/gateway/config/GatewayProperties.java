package dev.emilabs.brasea.gateway.config;

import jakarta.validation.constraints.NotNull;
import java.net.URI;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "brasea.gateway")
public record GatewayProperties(@NotNull URI identityBaseUrl, boolean oidcEnabled, String publicBaseUrl) {

  public GatewayProperties {
    if (identityBaseUrl == null || identityBaseUrl.getHost() == null) {
      throw new IllegalArgumentException("O destino do identity-service é obrigatório.");
    }
    if (identityBaseUrl.getUserInfo() != null) {
      throw new IllegalArgumentException("O destino do identity-service não aceita credencial na URL.");
    }
    String host = identityBaseUrl.getHost();
    if (!"127.0.0.1".equals(host) && !"localhost".equals(host)) {
      throw new IllegalArgumentException("O destino do identity-service precisa permanecer no loopback.");
    }
    if (publicBaseUrl == null || publicBaseUrl.isBlank()) {
      publicBaseUrl = "http://localhost:5173";
    }
  }
}
