package dev.emilabs.brasea.identity.profile.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "user_profiles")
class UserProfileEntity {

  @Id
  private UUID id;

  @Column(name = "external_issuer", nullable = false, updatable = false, length = 255)
  private String externalIssuer;

  @Column(name = "external_subject", nullable = false, updatable = false, length = 255)
  private String externalSubject;

  @Column(name = "display_name", nullable = false, length = 80)
  private String displayName;

  @Column(length = 254)
  private String email;

  @Column(name = "email_verified", nullable = false)
  private boolean emailVerified;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version
  @Column(nullable = false)
  private long version;

  protected UserProfileEntity() {}

  UUID id() {
    return id;
  }

  String externalIssuer() {
    return externalIssuer;
  }

  String externalSubject() {
    return externalSubject;
  }

  String displayName() {
    return displayName;
  }

  String email() {
    return email;
  }

  boolean emailVerified() {
    return emailVerified;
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

  void replaceMutable(String displayName, String email, boolean emailVerified, String status, Instant updatedAt) {
    this.displayName = displayName;
    this.email = email;
    this.emailVerified = emailVerified;
    this.status = status;
    this.updatedAt = updatedAt;
  }

  static UserProfileEntity create(
      UUID id,
      String issuer,
      String subject,
      String displayName,
      String email,
      boolean emailVerified,
      String status,
      Instant createdAt,
      Instant updatedAt) {
    UserProfileEntity entity = new UserProfileEntity();
    entity.id = id;
    entity.externalIssuer = issuer;
    entity.externalSubject = subject;
    entity.displayName = displayName;
    entity.email = email;
    entity.emailVerified = emailVerified;
    entity.status = status;
    entity.createdAt = createdAt;
    entity.updatedAt = updatedAt;
    entity.version = 0;
    return entity;
  }
}
