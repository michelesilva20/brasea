package dev.emilabs.brasea.identity.profile.application;

import dev.emilabs.brasea.identity.profile.domain.UserProfile;

public record ProfileResult(UserProfile profile, boolean created) {}
