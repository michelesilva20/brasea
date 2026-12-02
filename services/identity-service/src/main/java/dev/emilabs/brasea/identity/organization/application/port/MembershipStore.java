package dev.emilabs.brasea.identity.organization.application.port;

import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.membership.domain.MembershipStatus;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface MembershipStore {

  Optional<String> findIdempotent(UUID actorId, String operation, String key, String requestHash);

  Membership requireMembership(UUID actorId, UUID organizationId);

  List<UUID> visibleUnitIds(UUID actorId, UUID organizationId);

  String assign(
      UUID actorId,
      Membership membership,
      List<UUID> unitIds,
      OrganizationAudit audit,
      String operation,
      String key,
      String requestHash);

  Membership replace(
      UUID actorId,
      Membership current,
      Membership revised,
      List<UUID> currentUnits,
      List<UUID> nextUnits,
      OrganizationAudit audit);

  List<MemberRecord> list(UUID actorId, UUID organizationId);

  Optional<MemberRecord> find(UUID actorId, UUID organizationId, UUID membershipId);

  record MemberRecord(
      Membership membership, String displayName, List<UUID> unitIds) {}
}
