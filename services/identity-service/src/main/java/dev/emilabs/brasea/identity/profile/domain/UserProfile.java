package dev.emilabs.brasea.identity.profile.domain;

import java.time.Instant;
import java.util.UUID;

/** Aggregate do perfil de negócio. Não guarda senha, token nem organização. */
public final class UserProfile {

  private final UUID id;
  private final ExternalIdentity externalIdentity;
  private final DisplayName displayName;
  private final EmailAddress email;
  private final ProfileStatus status;
  private final Instant createdAt;
  private final Instant updatedAt;
  private final long version;

  private UserProfile(
      UUID id,
      ExternalIdentity externalIdentity,
      DisplayName displayName,
      EmailAddress email,
      ProfileStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    if (id == null || externalIdentity == null || displayName == null || email == null || status == null) {
      throw new InvalidProfileException("O perfil está incompleto.");
    }
    if (createdAt == null || updatedAt == null || updatedAt.isBefore(createdAt) || version < 0) {
      throw new InvalidProfileException("O perfil tem datas ou versão incoerentes.");
    }
    this.id = id;
    this.externalIdentity = externalIdentity;
    this.displayName = displayName;
    this.email = email;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static UserProfile provision(
      UUID id, ExternalIdentity identity, DisplayName displayName, EmailAddress email, Instant now) {
    return new UserProfile(id, identity, displayName, email, ProfileStatus.ACTIVE, now, now, 0);
  }

  public static UserProfile restore(
      UUID id,
      ExternalIdentity identity,
      DisplayName displayName,
      EmailAddress email,
      ProfileStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    return new UserProfile(id, identity, displayName, email, status, createdAt, updatedAt, version);
  }

  public UserProfile rename(DisplayName next, Instant now) {
    requireActive();
    if (displayName.value().equals(next.value())) {
      return this;
    }
    return new UserProfile(id, externalIdentity, next, email, status, createdAt, now, version);
  }

  public UserProfile withAuthenticationEmail(EmailAddress next, Instant now) {
    if (sameEmail(next)) {
      return this;
    }
    return new UserProfile(id, externalIdentity, displayName, next, status, createdAt, now, version);
  }

  public UserProfile suspend(Instant now) {
    if (status == ProfileStatus.SUSPENDED) {
      return this;
    }
    return new UserProfile(id, externalIdentity, displayName, email, ProfileStatus.SUSPENDED, createdAt, now, version);
  }

  public void requireActive() {
    if (status != ProfileStatus.ACTIVE) {
      throw new ProfileSuspendedException();
    }
  }

  public boolean sameEmail(EmailAddress other) {
    String current = email.value();
    String incoming = other.value();
    if (current == null) {
      return incoming == null;
    }
    return current.equals(incoming) && email.verified() == other.verified();
  }

  public UUID id() {
    return id;
  }

  public ExternalIdentity externalIdentity() {
    return externalIdentity;
  }

  public DisplayName displayName() {
    return displayName;
  }

  public EmailAddress email() {
    return email;
  }

  public ProfileStatus status() {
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
