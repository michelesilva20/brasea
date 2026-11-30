package dev.emilabs.brasea.identity.profile.adapter.web;

import dev.emilabs.brasea.identity.profile.application.EnsureUserProfile;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.application.UpdateCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.application.port.ProfileStore;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class ProfileUseCases {

  @Bean
  Clock profileClock() {
    return Clock.systemUTC();
  }

  @Bean
  EnsureUserProfile ensureUserProfile(
      ProfileStore store, Clock profileClock, @Value("${brasea.identity.provisioning-enabled:false}") boolean enabled) {
    return new EnsureUserProfile(store, profileClock, enabled);
  }

  @Bean
  GetCurrentUserProfile getCurrentUserProfile(ProfileStore store) {
    return new GetCurrentUserProfile(store);
  }

  @Bean
  UpdateCurrentUserProfile updateCurrentUserProfile(ProfileStore store, Clock profileClock) {
    return new UpdateCurrentUserProfile(store, profileClock);
  }
}
