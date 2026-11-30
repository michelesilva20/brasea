package dev.emilabs.brasea.identity.profile.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class UserProfileTest {

  private final Instant now = Instant.parse("2026-11-30T12:00:00Z");
  private final ExternalIdentity identity = new ExternalIdentity("http://localhost:8180/realms/brasea", "subject-dev");

  @Test
  void provisionStartsActiveAndKeepsTheExternalIdentity() {
    UserProfile profile = sample();
    assertThat(profile.status()).isEqualTo(ProfileStatus.ACTIVE);
    assertThat(profile.version()).isZero();
    assertThat(profile.externalIdentity()).isEqualTo(identity);
    assertThat(profile.createdAt()).isEqualTo(now);
    assertThat(profile.email().verified()).isFalse();
  }

  @Test
  void rejectsBlankSubjectAndInvalidDisplayName() {
    assertThatThrownBy(() -> new ExternalIdentity("http://localhost:8180/realms/brasea", " "))
        .isInstanceOf(InvalidProfileException.class);
    assertThatThrownBy(() -> new DisplayName(" A "))
        .isInstanceOf(InvalidProfileException.class);
    assertThatThrownBy(() -> new ExternalIdentity("not-a-url", "subject"))
        .isInstanceOf(InvalidProfileException.class);
  }

  @Test
  void renameKeepsIdentityAndRejectsASuspendedProfile() {
    UserProfile original = sample();
    UserProfile renamed = original.rename(new DisplayName("Nome novo"), now.plusSeconds(5));
    assertThat(renamed.displayName().value()).isEqualTo("Nome novo");
    assertThat(renamed.externalIdentity()).isEqualTo(identity);
    assertThat(renamed.id()).isEqualTo(original.id());
    assertThat(original.rename(new DisplayName("  Usuário   de desenvolvimento "), now.plusSeconds(9))).isSameAs(original);
    UserProfile suspended = original.suspend(now.plusSeconds(1));
    assertThat(suspended.status()).isEqualTo(ProfileStatus.SUSPENDED);
    assertThatThrownBy(() -> suspended.rename(new DisplayName("Outro nome"), now.plusSeconds(2)))
        .isInstanceOf(ProfileSuspendedException.class);
    assertThat(suspended.suspend(now.plusSeconds(3)).status()).isEqualTo(ProfileStatus.SUSPENDED);
  }

  @Test
  void emailSyncDoesNotReplaceTheDisplayName() {
    UserProfile updated = sample().withAuthenticationEmail(new EmailAddress("outro@localhost", true), now.plusSeconds(2));
    assertThat(updated.displayName().value()).isEqualTo("Usuário de desenvolvimento");
    assertThat(updated.email().value()).isEqualTo("outro@localhost");
    assertThat(updated.email().verified()).isTrue();
    assertThat(updated.externalIdentity()).isEqualTo(identity);
  }

  @Test
  void discardsAnUnusableEmailClaim() {
    assertThat(new EmailAddress("sem-arroba", true).value()).isNull();
    assertThat(new EmailAddress("sem-arroba", true).verified()).isFalse();
  }

  private UserProfile sample() {
    return UserProfile.provision(
        UUID.randomUUID(),
        identity,
        new DisplayName("Usuário de desenvolvimento"),
        new EmailAddress("brasea.dev@localhost", false),
        now);
  }
}
