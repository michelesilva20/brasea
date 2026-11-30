package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyKey;
import dev.emilabs.brasea.identity.organization.domain.MembershipAssignmentDisabledException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

public final class AssignOrganizationMember {

  private final MembershipStore memberships;
  private final Clock clock;
  private final boolean enabled;

  public AssignOrganizationMember(MembershipStore memberships, Clock clock, boolean enabled) {
    this.memberships = memberships;
    this.clock = clock;
    this.enabled = enabled;
  }

  public String execute(
      UserProfile actor, UUID organizationId, UUID profileId, MembershipRole role, List<UUID> unitIds, String key, String correlationId) {
    if (!enabled) {
      throw new MembershipAssignmentDisabledException();
    }
    OrganizationAccess.requireActiveProfile(actor);
    String idempotency = new IdempotencyKey(key).value();
    List<UUID> units = unitIds.stream().distinct().sorted().toList();
    String hash = RequestHash.of(organizationId.toString(), profileId.toString(), role.name(), units.toString());
    return memberships.findIdempotent(actor.id(), "assign-membership", idempotency, hash).orElseGet(() -> {
      var now = clock.instant();
      Membership membership = Membership.subordinate(UUID.randomUUID(), organizationId, profileId, role, now);
      var audit = OrganizationAudit.membership(
          organizationId, membership.id(), "MEMBERSHIP_CREATED", actor.id(), correlationId, "role=" + role.name(), now);
      return memberships.assign(actor.id(), membership, units, audit, "assign-membership", idempotency, hash);
    });
  }
}
