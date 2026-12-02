package dev.emilabs.brasea.identity.profile.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "profile_audit")
class ProfileAuditEntity {

  @Id
  private UUID id;

  @Column(name = "profile_id", nullable = false, updatable = false)
  private UUID profileId;

  @Column(name = "event_type", nullable = false, updatable = false, length = 32)
  private String eventType;

  @Column(name = "actor_issuer", nullable = false, updatable = false, length = 255)
  private String actorIssuer;

  @Column(name = "actor_subject", nullable = false, updatable = false, length = 255)
  private String actorSubject;

  @Column(name = "correlation_id", nullable = false, updatable = false, length = 64)
  private String correlationId;

  @Column(name = "changed_fields", nullable = false, updatable = false, length = 120)
  private String changedFields;

  @Column(name = "occurred_at", nullable = false, updatable = false)
  private Instant occurredAt;

  protected ProfileAuditEntity() {}

  static ProfileAuditEntity create(
      UUID id,
      UUID profileId,
      String eventType,
      String actorIssuer,
      String actorSubject,
      String correlationId,
      String changedFields,
      Instant occurredAt) {
    ProfileAuditEntity entity = new ProfileAuditEntity();
    entity.id = id;
    entity.profileId = profileId;
    entity.eventType = eventType;
    entity.actorIssuer = actorIssuer;
    entity.actorSubject = actorSubject;
    entity.correlationId = correlationId;
    entity.changedFields = changedFields;
    entity.occurredAt = occurredAt;
    return entity;
  }
}
