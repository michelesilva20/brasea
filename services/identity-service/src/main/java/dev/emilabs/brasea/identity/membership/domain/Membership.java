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
  private final long version;

  private Membership(
      UUID id,
      UUID organizationId,
      UUID userProfileId,
      MembershipRole role,
      MembershipStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    if (id == null || organizationId == null || userProfileId == null || role == null
        || status == null || createdAt == null || updatedAt == null || version < 0) {
      throw new InvalidMembershipException("O vínculo precisa de perfil, organização e papel.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.userProfileId = userProfileId;
    this.role = role;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static Membership owner(UUID id, UUID organizationId, UUID userProfileId, Instant now) {
    return new Membership(id, organizationId, userProfileId, MembershipRole.OWNER, MembershipStatus.ACTIVE, now, now, 0);
  }

  public static Membership subordinate(
      UUID id, UUID organizationId, UUID userProfileId, MembershipRole role, Instant now) {
    if (role == null || !role.subordinate()) {
      throw new InvalidMembershipException("Este fluxo não cria proprietário.");
    }
    return new Membership(id, organizationId, userProfileId, role, MembershipStatus.ACTIVE, now, now, 0);
  }

  public static Membership restore(
      UUID id,
      UUID organizationId,
      UUID userProfileId,
      MembershipRole role,
      MembershipStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    return new Membership(id, organizationId, userProfileId, role, status, createdAt, updatedAt, version);
  }

  public boolean activeOwner() {
    return role == MembershipRole.OWNER && status == MembershipStatus.ACTIVE;
  }

  public Membership changeRole(MembershipRole next, Instant now) {
    protectOwner();
    if (next == null || !next.subordinate()) {
      throw new InvalidMembershipException("Este fluxo não atribui proprietário.");
    }
    if (next == role) {
      return this;
    }
    return copy(next, status, now);
  }

  public Membership suspend(Instant now) {
    protectOwner();
    if (status == MembershipStatus.SUSPENDED) {
      return this;
    }
    if (status != MembershipStatus.ACTIVE) {
      throw new InvalidMembershipException("Somente um vínculo ativo pode ser suspenso.");
    }
    return copy(role, MembershipStatus.SUSPENDED, now);
  }

  public Membership reactivate(Instant now) {
    protectOwner();
    if (status == MembershipStatus.ACTIVE) {
      return this;
    }
    if (status != MembershipStatus.SUSPENDED) {
      throw new InvalidMembershipException("Somente um vínculo suspenso pode voltar a ficar ativo.");
    }
    return copy(role, MembershipStatus.ACTIVE, now);
  }

  private void protectOwner() {
    if (role == MembershipRole.OWNER) {
      throw new InvalidMembershipException("O proprietário não é alterado por este fluxo.");
    }
  }

  private Membership copy(MembershipRole nextRole, MembershipStatus nextStatus, Instant now) {
    return new Membership(id, organizationId, userProfileId, nextRole, nextStatus, createdAt, now, version + 1);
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

  public long version() {
    return version;
  }
}
