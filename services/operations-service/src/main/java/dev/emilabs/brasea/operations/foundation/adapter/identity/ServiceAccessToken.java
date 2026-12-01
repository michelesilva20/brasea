package dev.emilabs.brasea.operations.foundation.adapter.identity;

import dev.emilabs.brasea.operations.foundation.config.OperationsProperties;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import java.time.Instant;
import java.util.concurrent.atomic.AtomicReference;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public final class ServiceAccessToken {

  public ServiceAccessToken(RestClient http, OperationsProperties properties) {
    this.http = http;
    this.properties = properties;
  }

  private final RestClient http;
  private final OperationsProperties properties;
  private final AtomicReference<Cached> cached = new AtomicReference<>();

  String current() {
    if (properties.clientSecret().isBlank()) {
      throw AuthorizationFailure.unavailable();
    }
    Cached current = cached.get();
    if (current != null && Instant.now().isBefore(current.expiresAt())) {
      return current.token();
    }
    synchronized (this) {
      current = cached.get();
      if (current != null && Instant.now().isBefore(current.expiresAt())) {
        return current.token();
      }
      TokenResponse response = request();
      if (response == null || response.access_token() == null || response.access_token().isBlank()) {
        throw AuthorizationFailure.unavailable();
      }
      long seconds = Math.max(1, response.expires_in() - 30);
      cached.set(new Cached(response.access_token(), Instant.now().plusSeconds(seconds)));
      return response.access_token();
    }
  }

  private TokenResponse request() {
    var form = new LinkedMultiValueMap<String, String>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", properties.clientId());
    form.add("client_secret", properties.clientSecret());
    form.add("scope", properties.authorizationScope());
    try {
      return http.post()
          .uri(properties.issuer() + "/protocol/openid-connect/token")
          .contentType(MediaType.APPLICATION_FORM_URLENCODED)
          .body(form)
          .retrieve()
          .body(TokenResponse.class);
    } catch (RestClientException exception) {
      AuthorizationFailure failure = AuthorizationFailure.unavailable();
      failure.initCause(exception);
      throw failure;
    }
  }

  private record Cached(String token, Instant expiresAt) {}

  record TokenResponse(String access_token, long expires_in) {}
}
