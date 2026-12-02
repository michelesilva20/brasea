package dev.emilabs.brasea.identity.profile.adapter.persistence;

import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import dev.emilabs.brasea.identity.profile.domain.DisplayName;
import dev.emilabs.brasea.identity.profile.domain.EmailAddress;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.ProfileAlreadyExistsException;
import dev.emilabs.brasea.identity.profile.domain.ProfileAudit;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProfileStatus;
import dev.emilabs.brasea.identity.profile.domain.ProfileVersionConflictException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class JpaProfileStore implements ProfileStore {

  private final UserProfileJpaRepository profiles;
  private final ProfileAuditJpaRepository audits;
  private final TransactionTemplate newTransaction;

  JpaProfileStore(
      UserProfileJpaRepository profiles,
      ProfileAuditJpaRepository audits,
      PlatformTransactionManager transactions) {
    this.profiles = profiles;
    this.audits = audits;
    this.newTransaction = new TransactionTemplate(transactions);
    this.newTransaction.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<UserProfile> find(ExternalIdentity identity) {
    return profiles
        .findByExternalIssuerAndExternalSubject(identity.issuer(), identity.subject())
        .map(JpaProfileStore::toDomain);
  }

  @Override
  public UserProfile insert(UserProfile profile, ProfileAudit audit) {
    try {
      UserProfile stored = newTransaction.execute(status -> {
        profiles.saveAndFlush(toNewEntity(profile));
        audits.saveAndFlush(toAudit(audit));
        return toDomain(profiles.findById(profile.id()).orElseThrow(ProfileNotFoundException::new));
      });
      if (stored == null) {
        throw new ProfileNotFoundException();
      }
      return stored;
    } catch (RuntimeException exception) {
      if (hasCause(exception, DataIntegrityViolationException.class)) {
        throw new ProfileAlreadyExistsException();
      }
      throw exception;
    }
  }

  @Override
  @Transactional
  public UserProfile update(UserProfile profile, long expectedVersion, ProfileAudit audit) {
    UserProfileEntity entity = profiles.findById(profile.id()).orElseThrow(ProfileNotFoundException::new);
    if (entity.version() != expectedVersion) {
      throw new ProfileVersionConflictException();
    }
    if (!entity.externalIssuer().equals(profile.externalIdentity().issuer())
        || !entity.externalSubject().equals(profile.externalIdentity().subject())) {
      throw new ProfileVersionConflictException();
    }
    entity.replaceMutable(
        profile.displayName().value(),
        profile.email().value(),
        profile.email().verified(),
        profile.status().name(),
        profile.updatedAt());
    try {
      profiles.saveAndFlush(entity);
      audits.saveAndFlush(toAudit(audit));
    } catch (ObjectOptimisticLockingFailureException conflict) {
      throw new ProfileVersionConflictException();
    }
    return toDomain(entity);
  }

  private static boolean hasCause(Throwable exception, Class<? extends Throwable> type) {
    Throwable current = exception;
    while (current != null) {
      if (type.isInstance(current)) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  private static UserProfile toDomain(UserProfileEntity entity) {
    return UserProfile.restore(
        entity.id(),
        new ExternalIdentity(entity.externalIssuer(), entity.externalSubject()),
        new DisplayName(entity.displayName()),
        new EmailAddress(entity.email(), entity.emailVerified()),
        ProfileStatus.valueOf(entity.status()),
        entity.createdAt(),
        entity.updatedAt(),
        entity.version());
  }

  private static UserProfileEntity toNewEntity(UserProfile profile) {
    return UserProfileEntity.create(
        profile.id(),
        profile.externalIdentity().issuer(),
        profile.externalIdentity().subject(),
        profile.displayName().value(),
        profile.email().value(),
        profile.email().verified(),
        profile.status().name(),
        profile.createdAt(),
        profile.updatedAt());
  }

  private static ProfileAuditEntity toAudit(ProfileAudit audit) {
    return ProfileAuditEntity.create(
        audit.id(),
        audit.profileId(),
        audit.type().name(),
        audit.actor().issuer(),
        audit.actor().subject(),
        audit.correlationId(),
        audit.changedFields(),
        audit.occurredAt());
  }
}
