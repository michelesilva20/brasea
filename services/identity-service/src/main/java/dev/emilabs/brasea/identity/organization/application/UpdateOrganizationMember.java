package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.membership.domain.MembershipStatus;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

public final class UpdateOrganizationMember {

  private final MembershipStore memberships;
  private final Clock clock;

  public UpdateOrganizationMember(MembershipStore memberships, Clock clock) {
    this.memberships = memberships;
    this.clock = clock;
  }

  public String execute(
      UserProfile actor,
      UUID organizationId,
      UUID membershipId,
      MembershipRole role,
      MembershipStatus status,
      List<UUID> unitIds,
      long expectedVersion,
      String correlationId) {
    OrganizationAccess.requireActiveProfile(actor);
    var current = memberships.find(actor.id(), organizationId, membershipId).orElseThrow(OrganizationNotFoundException::new);
    if (current.membership().version() != expectedVersion) {
      throw new dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException();
    }
    var now = clock.instant();
    Membership revised = current.membership();
    if (role != revised.role()) {
      revised = revised.changeRole(role, now);
    }
    if (status == MembershipStatus.SUSPENDED) {
      revised = revised.suspend(revised.updatedAt().equals(now) ? now.plusMillis(1) : now);
    } else if (status == MembershipStatus.ACTIVE && current.membership().status() == MembershipStatus.SUSPENDED) {
      revised = revised.reactivate(now);
    } else if (status != MembershipStatus.ACTIVE) {
      throw new dev.emilabs.brasea.identity.membership.domain.InvalidMembershipException("O status aceito é ativo ou suspenso.");
    }
    List<UUID> nextUnits = unitIds.stream().distinct().sorted().toList();
    boolean changed = revised.version() != current.membership().version() || !nextUnits.equals(current.unitIds());
    OrganizationAudit audit = null;
    if (changed) {
      audit = OrganizationAudit.membership(
          organizationId,
          current.membership().id(),
          eventOf(current.membership(), revised, !nextUnits.equals(current.unitIds())),
          actor.id(),
          correlationId,
          "role=" + revised.role().name() + ";status=" + revised.status().name() + ";units=" + nextUnits.size(),
          now);
    }
    Membership saved = memberships.replace(actor.id(), current.membership(), revised, current.unitIds(), nextUnits, audit);
    return BusinessJson.member(saved, current.displayName(), changed ? nextUnits : current.unitIds());
  }

  private static String eventOf(Membership current, Membership revised, boolean unitsChanged) {
    if (current.status() != MembershipStatus.SUSPENDED && revised.status() == MembershipStatus.SUSPENDED) {
      return "MEMBERSHIP_SUSPENDED";
    }
    if (current.status() == MembershipStatus.SUSPENDED && revised.status() == MembershipStatus.ACTIVE) {
      return "MEMBERSHIP_REACTIVATED";
    }
    if (current.role() != revised.role()) {
      return "MEMBERSHIP_ROLE_CHANGED";
    }
    if (unitsChanged) {
      return "UNIT_ASSIGNMENTS_CHANGED";
    }
    return "MEMBERSHIP_ROLE_CHANGED";
  }
}
