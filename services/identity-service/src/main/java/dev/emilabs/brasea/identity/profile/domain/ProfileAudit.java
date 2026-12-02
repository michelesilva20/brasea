package dev.emilabs.brasea.identity.profile.domain;

import java.time.Instant;
import java.util.UUID;

public record ProfileAudit(
    UUID id,
    UUID profileId,
    ProfileAuditType type,
    ExternalIdentity actor,
    String correlationId,
    String changedFields,
    Instant occurredAt) {

  public ProfileAudit {
    if (id == null || profileId == null || type == null || actor == null || occurredAt == null) {
      throw new InvalidProfileException("A auditoria está incompleta.");
    }
    if (correlationId == null || !correlationId.matches("[A-Za-z0-9-]{1,64}")) {
      throw new InvalidProfileException("A auditoria precisa de um correlation id seguro.");
    }
    changedFields = changedFields == null ? "" : changedFields;
  }

  public static ProfileAudit provisioned(UUID profileId, ExternalIdentity actor, String correlationId, Instant when) {
    return new ProfileAudit(UUID.randomUUID(), profileId, ProfileAuditType.PROFILE_PROVISIONED, actor, correlationId, "", when);
  }

  public static ProfileAudit updated(
      UUID profileId, ExternalIdentity actor, String correlationId, String changedFields, Instant when) {
    return new ProfileAudit(UUID.randomUUID(), profileId, ProfileAuditType.PROFILE_UPDATED, actor, correlationId, changedFields, when);
  }
}
