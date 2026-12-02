package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitNotFoundException;
import dev.emilabs.brasea.identity.membership.domain.AccessScope;
import dev.emilabs.brasea.identity.membership.domain.BusinessPermission;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.RolePermissions;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAccessDeniedException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

public final class DecideBusinessAuthorization {

  private final MembershipStore memberships;

  public DecideBusinessAuthorization(MembershipStore memberships) {
    this.memberships = memberships;
  }

  public String execute(UserProfile profile, UUID organizationId, UUID unitId, String permissionCode) {
    if (organizationId == null) {
      throw new InvalidAuthorizationDecisionException("Informe a organização da operação.");
    }
    BusinessPermission permission = permission(permissionCode);
    OrganizationAccess.requireActiveProfile(profile);
    Membership membership = memberships.requireMembership(profile.id(), organizationId);
    var units = memberships.visibleUnitIds(profile.id(), organizationId);
    AccessScope scope = RolePermissions.scope(membership.role());
    if (scope == AccessScope.UNIT && unitId == null) {
      throw new BusinessUnitNotAuthorizedException();
    }
    if (unitId != null && units.stream().noneMatch(unitId::equals)) {
      throw new BusinessUnitNotFoundException();
    }
    if (!RolePermissions.allows(membership.role(), membership.status(), permission)) {
      throw new OrganizationAccessDeniedException();
    }
    return "{"
        + "\"profileId\":\"" + profile.id() + "\""
        + ",\"organizationId\":\"" + organizationId + "\""
        + ",\"unitId\":" + (unitId == null ? "null" : "\"" + unitId + "\"")
        + ",\"permission\":\"" + permission.code() + "\""
        + ",\"catalogVersion\":\"" + BusinessPermission.CATALOG_VERSION + "\""
        + "}";
  }

  private static BusinessPermission permission(String code) {
    if (code == null || code.isBlank()) {
      throw new OrganizationAccessDeniedException();
    }
    for (BusinessPermission permission : BusinessPermission.values()) {
      if (permission.code().equals(code)) {
        return permission;
      }
    }
    throw new OrganizationAccessDeniedException();
  }
}
