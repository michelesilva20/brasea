package dev.emilabs.brasea.operations.foundation.application;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.util.UUID;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Component
public class InspectAuthorizedContext {

  private final BusinessAuthorizationPort authorization;
  private final TenantContextPort tenants;

  public InspectAuthorizedContext(BusinessAuthorizationPort authorization, TenantContextPort tenants) {
    this.authorization = authorization;
    this.tenants = tenants;
  }

  @Transactional
  public AuthorizedTenant execute(
      String accessToken, UUID organizationId, UUID unitId, String permission, String correlationId) {
    RequestedOperation request = new RequestedOperation(organizationId, unitId, permission);
    if (!RequestedOperation.FOUNDATION_PERMISSION.equals(request.permission())) {
      throw AuthorizationFailure.denied();
    }
    AuthorizedTenant decision = authorization.authorize(accessToken, request, correlationId);
    if (!request.organizationId().equals(decision.organizationId())
        || !RequestedOperation.FOUNDATION_PERMISSION.equals(decision.permission())) {
      throw AuthorizationFailure.denied();
    }
    if (request.unitId() != null && !request.unitId().equals(decision.unitId())) {
      throw AuthorizationFailure.unit();
    }
    AuthorizedTenant authorized = new AuthorizedTenant(
        decision.profileId(),
        decision.organizationId(),
        decision.unitId(),
        decision.permission(),
        correlationId);
    tenants.bind(authorized);
    return authorized;
  }
}
