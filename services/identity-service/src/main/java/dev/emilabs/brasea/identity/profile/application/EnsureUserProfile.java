package dev.emilabs.brasea.identity.profile.application;

import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import dev.emilabs.brasea.identity.profile.domain.ProfileAlreadyExistsException;
import dev.emilabs.brasea.identity.profile.domain.ProfileAudit;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProvisioningDisabledException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.UUID;

public final class EnsureUserProfile {

  private final ProfileStore store;
  private final Clock clock;
  private final boolean provisioningEnabled;

  public EnsureUserProfile(ProfileStore store, Clock clock, boolean provisioningEnabled) {
    this.store = store;
    this.clock = clock;
    this.provisioningEnabled = provisioningEnabled;
  }

  public ProfileResult execute(AuthenticatedPerson person, String correlationId) {
    var existing = store.find(person.identity());
    if (existing.isPresent()) {
      return new ProfileResult(syncEmail(existing.get(), person, correlationId), false);
    }
    if (!provisioningEnabled) {
      throw new ProvisioningDisabledException();
    }
    var now = clock.instant();
    var created = UserProfile.provision(
        UUID.randomUUID(), person.identity(), person.suggestedName(), person.email(), now);
    var audit = ProfileAudit.provisioned(created.id(), person.identity(), correlationId, now);
    try {
      return new ProfileResult(store.insert(created, audit), true);
    } catch (ProfileAlreadyExistsException conflict) {
      return new ProfileResult(store.find(person.identity()).orElseThrow(ProfileNotFoundException::new), false);
    }
  }

  private UserProfile syncEmail(UserProfile current, AuthenticatedPerson person, String correlationId) {
    if (person.email().value() == null || current.sameEmail(person.email())) {
      return current;
    }
    var now = clock.instant();
    var updated = current.withAuthenticationEmail(person.email(), now);
    var audit = ProfileAudit.updated(current.id(), person.identity(), correlationId, "email", now);
    return store.update(updated, current.version(), audit);
  }
}
