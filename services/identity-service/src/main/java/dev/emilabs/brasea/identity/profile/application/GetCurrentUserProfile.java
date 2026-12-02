package dev.emilabs.brasea.identity.profile.application;

import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;

public final class GetCurrentUserProfile {

  private final ProfileStore store;

  public GetCurrentUserProfile(ProfileStore store) {
    this.store = store;
  }

  public UserProfile execute(ExternalIdentity identity) {
    return store.find(identity).orElseThrow(ProfileNotFoundException::new);
  }
}
