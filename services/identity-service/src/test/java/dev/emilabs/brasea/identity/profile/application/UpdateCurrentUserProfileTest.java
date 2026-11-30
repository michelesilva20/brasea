package dev.emilabs.brasea.identity.profile.application;

import static org.assertj.core.api.Assertions.assertThat;

import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import dev.emilabs.brasea.identity.profile.domain.DisplayName;
import dev.emilabs.brasea.identity.profile.domain.EmailAddress;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.ProfileAudit;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UpdateCurrentUserProfileTest {

  @Test
  void unchangedDisplayNameDoesNotPersistOrAudit() {
    Instant now = Instant.parse("2026-11-30T12:00:00Z");
    ExternalIdentity identity = new ExternalIdentity("http://localhost:8180/realms/brasea", "subject-dev");
    UserProfile profile = UserProfile.provision(
        UUID.randomUUID(), identity, new DisplayName("Usuário da plataforma"), new EmailAddress(null, false), now);
    RecordingStore store = new RecordingStore(profile);
    var useCase = new UpdateCurrentUserProfile(store, Clock.fixed(now.plusSeconds(30), ZoneOffset.UTC));

    UserProfile result = useCase.execute(identity, new DisplayName("  Usuário   da plataforma "), 0, "profile-same-001");

    assertThat(result).isSameAs(profile);
    assertThat(result.version()).isZero();
    assertThat(store.updates).isZero();
  }

  private static final class RecordingStore implements ProfileStore {
    private final UserProfile current;
    private int updates;

    private RecordingStore(UserProfile current) {
      this.current = current;
    }

    @Override
    public Optional<UserProfile> find(ExternalIdentity identity) {
      return Optional.of(current);
    }

    @Override
    public UserProfile insert(UserProfile profile, ProfileAudit audit) {
      throw new UnsupportedOperationException();
    }

    @Override
    public UserProfile update(UserProfile profile, long expectedVersion, ProfileAudit audit) {
      updates++;
      return profile;
    }
  }
}
