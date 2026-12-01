package dev.emilabs.brasea.operations.foundation.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class InspectAuthorizedContextTest {

  private final UUID organizationId = UUID.randomUUID();
  private final UUID profileId = UUID.randomUUID();
  private final RecordingPort authorization = new RecordingPort();
  private final RecordingContext tenants = new RecordingContext();
  private final InspectAuthorizedContext useCase = new InspectAuthorizedContext(authorization, tenants);

  @Test
  void authorizedDecisionBindsTheSameTenant() {
    authorization.answer = new AuthorizedTenant(profileId, organizationId, null, "catalog.read", null);
    AuthorizedTenant tenant = useCase.execute("user-token", organizationId, null, null, "corr-1");
    assertThat(tenant.profileId()).isEqualTo(profileId);
    assertThat(tenant.correlationId()).isEqualTo("corr-1");
    assertThat(tenants.bound).isEqualTo(tenant);
    assertThat(authorization.calls).isEqualTo(1);
  }

  @Test
  void unknownPermissionDoesNotCallIdentity() {
    assertThatThrownBy(() -> useCase.execute("user-token", organizationId, null, "not.a.permission", "corr"))
        .isInstanceOf(AuthorizationFailure.class)
        .extracting("code")
        .isEqualTo("ACCESS_DENIED");
    assertThat(authorization.calls).isZero();
    assertThat(tenants.bound).isNull();
  }

  @Test
  void missingOrganizationDoesNotCallIdentity() {
    assertThatThrownBy(() -> useCase.execute("user-token", null, null, "catalog.read", "corr"))
        .extracting("code")
        .isEqualTo("TENANT_CONTEXT_REQUIRED");
    assertThat(authorization.calls).isZero();
  }

  @Test
  void timeoutDoesNotBindContext() {
    authorization.failure = AuthorizationFailure.timeout();
    assertThatThrownBy(() -> useCase.execute("user-token", organizationId, null, "catalog.read", "corr"))
        .extracting("code")
        .isEqualTo("AUTHORIZATION_TIMEOUT");
    assertThat(tenants.bound).isNull();
  }

  @Test
  void unavailableDoesNotAuthorize() {
    authorization.failure = AuthorizationFailure.unavailable();
    assertThatThrownBy(() -> useCase.execute("user-token", organizationId, null, "catalog.read", "corr"))
        .extracting("code")
        .isEqualTo("IDENTITY_UNAVAILABLE");
    assertThat(tenants.bound).isNull();
  }

  @Test
  void decisionForAnotherOrganizationIsRejected() {
    authorization.answer = new AuthorizedTenant(profileId, UUID.randomUUID(), null, "catalog.read", null);
    assertThatThrownBy(() -> useCase.execute("user-token", organizationId, null, "catalog.read", "corr"))
        .extracting("code")
        .isEqualTo("ACCESS_DENIED");
    assertThat(tenants.bound).isNull();
  }

  @Test
  void decisionForAnotherUnitIsRejected() {
    UUID unitId = UUID.randomUUID();
    authorization.answer = new AuthorizedTenant(profileId, organizationId, UUID.randomUUID(), "catalog.read", null);
    assertThatThrownBy(() -> useCase.execute("user-token", organizationId, unitId, "catalog.read", "corr"))
        .extracting("code")
        .isEqualTo("BUSINESS_UNIT_NOT_AUTHORIZED");
    assertThat(tenants.bound).isNull();
  }

  @Test
  void blankPermissionAsksOnlyTheFoundationPermission() {
    authorization.answer = new AuthorizedTenant(profileId, organizationId, null, RequestedOperation.FOUNDATION_PERMISSION, null);
    useCase.execute("user-token", organizationId, null, "  ", "corr");
    assertThat(authorization.request.permission()).isEqualTo("catalog.read");
  }

  private static final class RecordingPort implements BusinessAuthorizationPort {
    private int calls;
    private AuthorizedTenant answer;
    private AuthorizationFailure failure;
    private RequestedOperation request;

    @Override
    public AuthorizedTenant authorize(String userAccessToken, RequestedOperation request, String correlationId) {
      calls++;
      this.request = request;
      if (failure != null) {
        throw failure;
      }
      return answer;
    }
  }

  private static final class RecordingContext implements TenantContextPort {
    private AuthorizedTenant bound;

    @Override
    public void bind(AuthorizedTenant tenant) {
      bound = tenant;
    }
  }
}
