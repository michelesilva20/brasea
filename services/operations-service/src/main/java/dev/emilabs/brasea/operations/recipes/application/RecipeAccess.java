package dev.emilabs.brasea.operations.recipes.application;

import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.AuditEntry;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado das fichas técnicas (matriz 2026.12.09): recipes.read para leitura
 * (OWNER, MANAGER e KITCHEN) e recipes.manage para escrita (OWNER). catalog.*, ingredients.*
 * e inventory.* não servem. A ordem Identity sem cache → conferência → transação → GUCs →
 * trabalho é a do mecanismo transversal {@link AuthorizedWork}.
 */
@Component
public class RecipeAccess {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  private final AuthorizedWork work;
  private final Clock clock;

  public RecipeAccess(AuthorizedWork work, Clock clock) {
    this.work = work;
    this.clock = clock;
  }

  public <T> T read(RecipeRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.RECIPES_READ, task);
  }

  public <T> T manage(RecipeRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(of(request), RequestedOperation.RECIPES_MANAGE, task);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  public static String requireIdempotencyKey(String key) {
    if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
      throw RecipeFailure.idempotencyKeyRequired();
    }
    return key;
  }

  public static void requireExpectedVersion(Long expected) {
    if (expected == null) {
      throw RecipeFailure.versionRequired();
    }
  }

  public static void requireVersion(Long expected, long current) {
    requireExpectedVersion(expected);
    if (expected != current) {
      throw RecipeFailure.versionConflict();
    }
  }

  public static String fingerprint(String operation, String... fields) {
    return RequestFingerprint.of(operation, fields);
  }

  public static AuditEntry audit(
      AuthorizedTenant tenant, UUID recipeId, String action, Set<String> fields, Integer versionNumber, Instant now) {
    return new AuditEntry(tenant.organizationId(), tenant.profileId(), recipeId, action, List.copyOf(fields), versionNumber,
        tenant.correlationId(), now);
  }

  private static AuthorizedWork.Request of(RecipeRequest request) {
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
