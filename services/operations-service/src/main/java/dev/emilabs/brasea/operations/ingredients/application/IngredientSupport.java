package dev.emilabs.brasea.operations.ingredients.application;

import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.AuditEntry;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Utilidades sem estado compartilhadas pelos casos de uso de ingredientes. */
public final class IngredientSupport {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  private IngredientSupport() {}

  public static String requireIdempotencyKey(String key) {
    if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
      throw IngredientFailure.idempotencyKeyRequired();
    }
    return key;
  }

  public static void requireExpectedVersion(Long expected) {
    if (expected == null) {
      throw IngredientFailure.versionRequired();
    }
  }

  public static void requireVersion(Long expected, long current) {
    requireExpectedVersion(expected);
    if (expected != current) {
      throw IngredientFailure.versionConflict();
    }
  }

  public static String fingerprint(String operation, String... fields) {
    return RequestFingerprint.of(operation, fields);
  }

  public static AuditEntry audit(
      AuthorizedTenant tenant, String entityType, UUID entityId, String action, Set<String> fields, Instant now) {
    return new AuditEntry(
        tenant.organizationId(), tenant.profileId(), entityType, entityId, action, List.copyOf(fields), tenant.correlationId(), now);
  }
}
