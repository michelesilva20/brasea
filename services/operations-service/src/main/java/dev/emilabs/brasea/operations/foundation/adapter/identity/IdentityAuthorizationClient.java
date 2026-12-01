package dev.emilabs.brasea.operations.foundation.adapter.identity;

import dev.emilabs.brasea.operations.foundation.application.BusinessAuthorizationPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.net.URI;
import java.util.UUID;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

public final class IdentityAuthorizationClient implements BusinessAuthorizationPort {

  private final RestClient http;
  private final ServiceAccessToken serviceTokens;
  private final URI identityBaseUrl;

  public IdentityAuthorizationClient(RestClient http, ServiceAccessToken serviceTokens, URI identityBaseUrl) {
    this.http = http;
    this.serviceTokens = serviceTokens;
    this.identityBaseUrl = identityBaseUrl;
  }

  @Override
  public AuthorizedTenant authorize(String userAccessToken, RequestedOperation request, String correlationId) {
    if (userAccessToken == null || userAccessToken.isBlank()) {
      throw AuthorizationFailure.denied();
    }
    String serviceToken = serviceTokens.current();
    try {
      Decision decision = http.post()
          .uri(identityBaseUrl + "/api/v1/identity/internal/authorization")
          .header("Authorization", "Bearer " + serviceToken)
          .header("Brasea-Actor-Token", userAccessToken)
          .header("X-Correlation-Id", correlationId == null ? "" : correlationId)
          .body(new Inquiry(request.organizationId(), request.unitId(), request.permission()))
          .retrieve()
          .body(Decision.class);
      if (decision == null || decision.catalogVersion() == null || decision.catalogVersion().isBlank()) {
        throw AuthorizationFailure.unavailable();
      }
      return new AuthorizedTenant(
          decision.profileId(), decision.organizationId(), decision.unitId(), decision.permission(), correlationId);
    } catch (AuthorizationFailure failure) {
      throw failure;
    } catch (RestClientResponseException exception) {
      int status = exception.getStatusCode().value();
      if (status == 504) {
        throw AuthorizationFailure.timeout();
      }
      if (status == 403 || status == 404) {
        String body = exception.getResponseBodyAsString();
        if (body.contains("BUSINESS_UNIT_NOT_FOUND") || body.contains("BUSINESS_UNIT_NOT_AUTHORIZED")) {
          throw AuthorizationFailure.unit();
        }
        throw AuthorizationFailure.denied();
      }
      throw AuthorizationFailure.unavailable();
    } catch (ResourceAccessException exception) {
      AuthorizationFailure failure = timedOut(exception) ? AuthorizationFailure.timeout() : AuthorizationFailure.unavailable();
      failure.initCause(exception);
      throw failure;
    } catch (RestClientException exception) {
      AuthorizationFailure failure = AuthorizationFailure.unavailable();
      failure.initCause(exception);
      throw failure;
    }
  }

  static boolean timedOut(Throwable error) {
    Throwable current = error;
    while (current != null) {
      if (current instanceof java.net.SocketTimeoutException
          || current instanceof java.net.http.HttpTimeoutException
          || current instanceof java.util.concurrent.TimeoutException) {
        return true;
      }
      String name = current.getClass().getSimpleName();
      String message = current.getMessage() == null ? "" : current.getMessage().toLowerCase();
      if (name.contains("Timeout") || message.contains("timed out") || message.contains("timeout")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  private record Inquiry(UUID organizationId, UUID unitId, String permission) {}

  private record Decision(UUID profileId, UUID organizationId, UUID unitId, String permission, String catalogVersion) {}
}
