package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitNotFoundException;
import dev.emilabs.brasea.identity.membership.domain.BusinessPermission;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.RolePermissions;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.Comparator;
import java.util.UUID;

public final class ResolveBusinessContext {

  private final MembershipStore memberships;

  public ResolveBusinessContext(MembershipStore memberships) {
    this.memberships = memberships;
  }

  public String execute(UserProfile profile, UUID organizationId, UUID unitId) {
    OrganizationAccess.requireActiveProfile(profile);
    Membership membership = memberships.requireMembership(profile.id(), organizationId);
    var units = memberships.visibleUnitIds(profile.id(), organizationId);
    if (unitId != null && units.stream().noneMatch(unitId::equals)) {
      throw new BusinessUnitNotFoundException();
    }
    String permissions = RolePermissions.granted(membership.role(), membership.status()).stream()
        .map(BusinessPermission::code)
        .sorted(Comparator.naturalOrder())
        .map(code -> "\"" + code + "\"")
        .reduce((left, right) -> left + "," + right)
        .orElse("");
    String unitList = units.stream().map(id -> "\"" + id + "\"").reduce((left, right) -> left + "," + right).orElse("");
    return "{"
        + "\"profileId\":\"" + profile.id() + "\""
        + ",\"organizationId\":\"" + organizationId + "\""
        + ",\"unitId\":" + (unitId == null ? "null" : "\"" + unitId + "\"")
        + ",\"role\":\"" + membership.role() + "\""
        + ",\"scope\":\"" + RolePermissions.scope(membership.role()) + "\""
        + ",\"catalogVersion\":\"" + BusinessPermission.CATALOG_VERSION + "\""
        + ",\"permissions\":[" + permissions + "]"
        + ",\"unitIds\":[" + unitList + "]"
        + "}";
  }
}
