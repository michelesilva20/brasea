package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "unit_assignments")
@IdClass(UnitAssignmentEntity.Key.class)
class UnitAssignmentEntity {

  @Id
  @Column(name = "membership_id", nullable = false, updatable = false)
  private UUID membershipId;

  @Id
  @Column(name = "business_unit_id", nullable = false, updatable = false)
  private UUID businessUnitId;

  @Column(name = "organization_id", nullable = false, updatable = false)
  private UUID organizationId;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected UnitAssignmentEntity() {}

  UUID membershipId() {
    return membershipId;
  }

  UUID businessUnitId() {
    return businessUnitId;
  }

  static UnitAssignmentEntity create(UUID membershipId, UUID organizationId, UUID businessUnitId, Instant createdAt) {
    UnitAssignmentEntity entity = new UnitAssignmentEntity();
    entity.membershipId = membershipId;
    entity.organizationId = organizationId;
    entity.businessUnitId = businessUnitId;
    entity.createdAt = createdAt;
    return entity;
  }

  static final class Key implements Serializable {
    public UUID membershipId;
    public UUID businessUnitId;

    public Key() {}

    @Override
    public boolean equals(Object other) {
      return other instanceof Key key && membershipId.equals(key.membershipId) && businessUnitId.equals(key.businessUnitId);
    }

    @Override
    public int hashCode() {
      return membershipId.hashCode() * 31 + businessUnitId.hashCode();
    }
  }
}
