package dev.emilabs.brasea.identity.profile.application.port;

import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.ProfileAudit;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.Optional;

public interface ProfileStore {

  Optional<UserProfile> find(ExternalIdentity identity);

  UserProfile insert(UserProfile profile, ProfileAudit audit);

  UserProfile update(UserProfile profile, long expectedVersion, ProfileAudit audit);
}
