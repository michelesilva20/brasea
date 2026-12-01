package dev.emilabs.brasea.operations.foundation.domain;

import java.util.UUID;

public record AuthorizedTenant(
    UUID profileId,
    UUID organizationId,
    UUID unitId,
    String permission,
    String correlationId) {

  public AuthorizedTenant {
    if (profileId == null || organizationId == null || permission == null || permission.isBlank()) {
      throw AuthorizationFailure.unavailable();
    }
  }
}
