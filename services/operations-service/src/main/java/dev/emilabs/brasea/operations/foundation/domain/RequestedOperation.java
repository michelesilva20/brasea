package dev.emilabs.brasea.operations.foundation.domain;

import java.util.UUID;

public record RequestedOperation(UUID organizationId, UUID unitId, String permission) {

  public static final String FOUNDATION_PERMISSION = "catalog.read";
  public static final String CATALOG_READ = "catalog.read";
  public static final String CATALOG_MANAGE = "catalog.manage";
  private static final java.util.Set<String> KNOWN = java.util.Set.of(CATALOG_READ, CATALOG_MANAGE);

  public RequestedOperation {
    if (organizationId == null) {
      throw AuthorizationFailure.contextRequired();
    }
    if (permission == null || permission.isBlank()) {
      permission = FOUNDATION_PERMISSION;
    }
    if (!KNOWN.contains(permission)) {
      throw AuthorizationFailure.denied();
    }
  }
}
