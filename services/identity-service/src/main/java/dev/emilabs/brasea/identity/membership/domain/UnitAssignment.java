package dev.emilabs.brasea.identity.membership.domain;

import java.time.Instant;
import java.util.UUID;

public record UnitAssignment(UUID membershipId, UUID organizationId, UUID businessUnitId, Instant createdAt) {

  public UnitAssignment {
    if (membershipId == null || organizationId == null || businessUnitId == null || createdAt == null) {
      throw new InvalidMembershipException("A unidade atribuída precisa do vínculo e da organização.");
    }
  }
}
