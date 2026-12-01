package dev.emilabs.brasea.operations.foundation.adapter.identity;

import dev.emilabs.brasea.operations.foundation.application.BusinessAuthorizationPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

@Component
@Profile("test")
public class TestAuthorizationPort implements BusinessAuthorizationPort {

  public static volatile AuthorizedTenant next;
  /** Decisão por requisição (token do ator, organização, unidade, permissão). Tem precedência sobre {@code next}. */
  public static volatile java.util.function.BiFunction<String, RequestedOperation, AuthorizedTenant> decider;
  public static volatile AuthorizationFailure failure;
  public static volatile boolean called;
  public static volatile String receivedToken;
  public static volatile String receivedCorrelation;

  public static void reset() {
    next = null;
    decider = null;
    failure = null;
    called = false;
    receivedToken = null;
    receivedCorrelation = null;
  }

  @Override
  public AuthorizedTenant authorize(String userAccessToken, RequestedOperation request, String correlationId) {
    called = true;
    receivedToken = userAccessToken;
    receivedCorrelation = correlationId;
    if (failure != null) {
      throw failure;
    }
    if (decider != null) {
      return decider.apply(userAccessToken, request);
    }
    if (next == null) {
      throw AuthorizationFailure.unavailable();
    }
    return next;
  }
}
