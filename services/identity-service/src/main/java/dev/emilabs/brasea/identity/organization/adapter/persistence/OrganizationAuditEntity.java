package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "organization_audit")
class OrganizationAuditEntity {

  @Id
  private UUID id;

  @Column(name = "organization_id", nullable = false, updatable = false)
  private UUID organizationId;

  @Column(name = "unit_id", updatable = false)
  private UUID unitId;

  @Column(name = "membership_id", updatable = false)
  private UUID membershipId;

  @Column(name = "event_type", nullable = false, updatable = false, length = 40)
  private String eventType;

  @Column(name = "actor_profile_id", nullable = false, updatable = false)
  private UUID actorProfileId;

  @Column(name = "correlation_id", nullable = false, updatable = false, length = 64)
  private String correlationId;

  @Column(name = "changed_fields", nullable = false, updatable = false, length = 160)
  private String changedFields;

  @Column(name = "occurred_at", nullable = false, updatable = false)
  private Instant occurredAt;

  protected OrganizationAuditEntity() {}

  static OrganizationAuditEntity create(
      UUID id,
      UUID organizationId,
      UUID unitId,
      UUID membershipId,
      String eventType,
      UUID actorProfileId,
      String correlationId,
      String changedFields,
      Instant occurredAt) {
    OrganizationAuditEntity entity = new OrganizationAuditEntity();
    entity.id = id;
    entity.organizationId = organizationId;
    entity.unitId = unitId;
    entity.membershipId = membershipId;
    entity.eventType = eventType;
    entity.actorProfileId = actorProfileId;
    entity.correlationId = correlationId;
    entity.changedFields = changedFields;
    entity.occurredAt = occurredAt;
    return entity;
  }
}
