package dev.emilabs.brasea.identity.membership.domain;

import java.time.Instant;
import java.util.UUID;

public final class Membership {

  private final UUID id;
  private final UUID organizationId;
  private final UUID userProfileId;
  private final MembershipRole role;
  private final MembershipStatus status;
  private final Instant createdAt;
  private final Instant updatedAt;

  private Membership(
      UUID id,
      UUID organizationId,
      UUID userProfileId,
      MembershipRole role,
      MembershipStatus status,
      Instant createdAt,
      Instant updatedAt) {
    if (id == null || organizationId == null || userProfileId == null || role == null
        || status == null || createdAt == null || updatedAt == null) {
      throw new InvalidMembershipException("O vínculo precisa de perfil, organização e papel.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.userProfileId = userProfileId;
    this.role = role;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
  }

  public static Membership owner(UUID id, UUID organizationId, UUID userProfileId, Instant now) {
    return new Membership(id, organizationId, userProfileId, MembershipRole.OWNER, MembershipStatus.ACTIVE, now, now);
  }

  public static Membership restore(
      UUID id,
      UUID organizationId,
      UUID userProfileId,
      MembershipRole role,
      MembershipStatus status,
      Instant createdAt,
      Instant updatedAt) {
    return new Membership(id, organizationId, userProfileId, role, status, createdAt, updatedAt);
  }

  public boolean activeOwner() {
    return role == MembershipRole.OWNER && status == MembershipStatus.ACTIVE;
  }

  public UUID id() {
    return id;
  }

  public UUID organizationId() {
    return organizationId;
  }

  public UUID userProfileId() {
    return userProfileId;
  }

  public MembershipRole role() {
    return role;
  }

  public MembershipStatus status() {
    return status;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public Instant updatedAt() {
    return updatedAt;
  }
}
