package dev.emilabs.brasea.operations.inventory.application;

import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventoryRequest;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado do estoque (matriz 2026.12.08): inventory.read para leitura,
 * inventory.manage para entrada, ajustes e estorno, inventory.count para contagem e perda.
 * ingredients.* e catalog.* não servem. Toda operação exige a unidade de negócio: o saldo
 * pertence a ela. A ordem Identity sem cache → conferência → transação → GUCs → trabalho é a
 * do mecanismo transversal {@link AuthorizedWork}.
 */
@Component
public class InventoryAccess {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  private final AuthorizedWork work;
  private final Clock clock;

  public InventoryAccess(AuthorizedWork work, Clock clock) {
    this.work = work;
    this.clock = clock;
  }

  public <T> T read(InventoryRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.INVENTORY_READ, task);
  }

  /** Permissão exigida pelo tipo: contagem e perda pedem inventory.count; o resto, inventory.manage. */
  public <T> T record(InventoryRequest request, MovementType type, Function<AuthorizedTenant, T> task) {
    String permission = type.countOrLoss() ? RequestedOperation.INVENTORY_COUNT : RequestedOperation.INVENTORY_MANAGE;
    return work.write(of(request), permission, task);
  }

  public <T> T manage(InventoryRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(of(request), RequestedOperation.INVENTORY_MANAGE, task);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  public static String requireIdempotencyKey(String key) {
    if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
      throw InventoryFailure.idempotencyKeyRequired();
    }
    return key;
  }

  public static String fingerprint(String operation, String... fields) {
    return RequestFingerprint.of(operation, fields);
  }

  private static AuthorizedWork.Request of(InventoryRequest request) {
    if (request.unitId() == null) {
      throw InventoryFailure.unitRequired();
    }
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
