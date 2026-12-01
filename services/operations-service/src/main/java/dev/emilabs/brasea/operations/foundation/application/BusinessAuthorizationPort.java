package dev.emilabs.brasea.operations.foundation.application;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;

public interface BusinessAuthorizationPort {

  AuthorizedTenant authorize(String userAccessToken, RequestedOperation request, String correlationId);
}
