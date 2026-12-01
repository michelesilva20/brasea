package dev.emilabs.brasea.operations.foundation.domain;

import java.util.UUID;

public record RequestedOperation(UUID organizationId, UUID unitId, String permission) {

  public static final String FOUNDATION_PERMISSION = "catalog.read";

  public RequestedOperation {
    if (organizationId == null) {
      throw AuthorizationFailure.contextRequired();
    }
    if (permission == null || permission.isBlank()) {
      permission = FOUNDATION_PERMISSION;
    }
    if (!FOUNDATION_PERMISSION.equals(permission)) {
      throw AuthorizationFailure.denied();
    }
  }
}
