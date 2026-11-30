package dev.emilabs.brasea.identity.organization.domain;

import java.time.Instant;
import java.util.UUID;

public record OrganizationAudit(
    UUID id,
    UUID organizationId,
    UUID unitId,
    UUID membershipId,
    String eventType,
    UUID actorProfileId,
    String correlationId,
    String changedFields,
    Instant occurredAt) {

  public static OrganizationAudit created(UUID organizationId, UUID actorProfileId, String correlationId, Instant now) {
    return event(organizationId, null, "ORGANIZATION_CREATED", actorProfileId, correlationId, "", now);
  }

  public static OrganizationAudit updated(
      UUID organizationId, UUID actorProfileId, String correlationId, String changedFields, Instant now) {
    return event(organizationId, null, "ORGANIZATION_UPDATED", actorProfileId, correlationId, changedFields, now);
  }

  public static OrganizationAudit unitCreated(
      UUID organizationId, UUID unitId, UUID actorProfileId, String correlationId, Instant now) {
    return event(organizationId, unitId, "BUSINESS_UNIT_CREATED", actorProfileId, correlationId, "", now);
  }

  public static OrganizationAudit unitUpdated(
      UUID organizationId, UUID unitId, UUID actorProfileId, String correlationId, String changedFields, Instant now) {
    return event(organizationId, unitId, "BUSINESS_UNIT_UPDATED", actorProfileId, correlationId, changedFields, now);
  }

  public static OrganizationAudit ownerCreated(UUID organizationId, UUID actorProfileId, String correlationId, Instant now) {
    return event(organizationId, null, "OWNER_MEMBERSHIP_CREATED", actorProfileId, correlationId, "role", now);
  }

  public static OrganizationAudit membership(
      UUID organizationId,
      UUID membershipId,
      String eventType,
      UUID actorProfileId,
      String correlationId,
      String changedFields,
      Instant now) {
    return new OrganizationAudit(
        UUID.randomUUID(), organizationId, null, membershipId, eventType, actorProfileId, correlationId, changedFields, now);
  }

  private static OrganizationAudit event(
      UUID organizationId, UUID unitId, String type, UUID actorProfileId, String correlationId, String changedFields, Instant now) {
    return new OrganizationAudit(UUID.randomUUID(), organizationId, unitId, null, type, actorProfileId, correlationId, changedFields, now);
  }
}
