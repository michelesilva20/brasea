package dev.emilabs.brasea.operations.catalog.application;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.AuditEntry;
import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/** Utilidades sem estado compartilhadas pelos casos de uso do catálogo. */
public final class CatalogSupport {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  private CatalogSupport() {}

  public static String requireIdempotencyKey(String key) {
    if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
      throw CatalogFailure.idempotencyKeyRequired();
    }
    return key;
  }

  public static void requireVersion(Long expected, long current) {
    if (expected == null) {
      throw CatalogFailure.versionRequired();
    }
    if (expected != current) {
      throw CatalogFailure.versionConflict();
    }
  }

  /** Hash canônico dos campos já normalizados, com prefixo de tamanho (sem ambiguidade de separador). */
  public static String canonicalHash(String operation, String... fields) {
    return RequestFingerprint.of(operation, fields);
  }

  public static AuditEntry audit(
      AuthorizedTenant tenant, String entityType, UUID entityId, String action, Set<String> fields, Instant now) {
    return new AuditEntry(
        tenant.organizationId(), tenant.profileId(), entityType, entityId, action, List.copyOf(fields), tenant.correlationId(), now);
  }
}
