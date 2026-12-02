package dev.emilabs.brasea.identity.profile.application;

import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import dev.emilabs.brasea.identity.profile.domain.DisplayName;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.ProfileAudit;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProfileVersionConflictException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;

public final class UpdateCurrentUserProfile {

  private final ProfileStore store;
  private final Clock clock;

  public UpdateCurrentUserProfile(ProfileStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  public UserProfile execute(ExternalIdentity identity, DisplayName displayName, long expectedVersion, String correlationId) {
    var current = store.find(identity).orElseThrow(ProfileNotFoundException::new);
    if (current.version() != expectedVersion) {
      throw new ProfileVersionConflictException();
    }
    var now = clock.instant();
    var renamed = current.rename(displayName, now);
    if (renamed == current) {
      return current;
    }
    var audit = ProfileAudit.updated(current.id(), identity, correlationId, "displayName", now);
    return store.update(renamed, expectedVersion, audit);
  }
}
