package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "memberships")
class MembershipEntity {

  @Id
  private UUID id;

  @Column(name = "organization_id", nullable = false, updatable = false)
  private UUID organizationId;

  @Column(name = "user_profile_id", nullable = false, updatable = false)
  private UUID userProfileId;

  @Column(nullable = false, length = 16)
  private String role;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Column(nullable = false)
  private long version;

  protected MembershipEntity() {}

  UUID id() {
    return id;
  }

  UUID organizationId() {
    return organizationId;
  }

  UUID userProfileId() {
    return userProfileId;
  }

  String role() {
    return role;
  }

  String status() {
    return status;
  }

  Instant createdAt() {
    return createdAt;
  }

  Instant updatedAt() {
    return updatedAt;
  }

  long version() {
    return version;
  }

  void replace(String role, String status, Instant updatedAt, long version) {
    this.role = role;
    this.status = status;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  static MembershipEntity create(
      UUID id,
      UUID organizationId,
      UUID userProfileId,
      String role,
      String status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    MembershipEntity entity = new MembershipEntity();
    entity.id = id;
    entity.organizationId = organizationId;
    entity.userProfileId = userProfileId;
    entity.role = role;
    entity.status = status;
    entity.createdAt = createdAt;
    entity.updatedAt = updatedAt;
    entity.version = version;
    return entity;
  }
}
