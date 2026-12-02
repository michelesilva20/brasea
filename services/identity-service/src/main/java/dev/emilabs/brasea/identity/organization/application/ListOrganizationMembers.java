package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

public final class ListOrganizationMembers {

  private final MembershipStore memberships;

  public ListOrganizationMembers(MembershipStore memberships) {
    this.memberships = memberships;
  }

  public String list(UserProfile actor, UUID organizationId) {
    OrganizationAccess.requireActiveProfile(actor);
    String items = memberships.list(actor.id(), organizationId).stream()
        .map(record -> BusinessJson.member(record.membership(), record.displayName(), record.unitIds()))
        .reduce((left, right) -> left + "," + right)
        .orElse("");
    return "[" + items + "]";
  }

  public String get(UserProfile actor, UUID organizationId, UUID membershipId) {
    OrganizationAccess.requireActiveProfile(actor);
    return memberships.find(actor.id(), organizationId, membershipId)
        .map(record -> BusinessJson.member(record.membership(), record.displayName(), record.unitIds()))
        .orElseThrow(OrganizationNotFoundException::new);
  }
}
