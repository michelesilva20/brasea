package dev.emilabs.brasea.operations.inventory.application.usecase;

import dev.emilabs.brasea.operations.inventory.application.InventoryAccess;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Created;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventoryRequest;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementRecord;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.NewMovement;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.StockItem;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryIdempotency;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryStore;
import dev.emilabs.brasea.operations.inventory.domain.InventoryRuleViolation;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import dev.emilabs.brasea.operations.inventory.domain.StockLedger;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Estorna uma movimentação com uma nova linha REVERSAL de efeito oposto; a original não muda.
 * O saldo é bloqueado antes de conferir se já houve estorno, então dois estornos simultâneos
 * são serializados; a restrição única do banco é a segunda barreira. Exige inventory.manage.
 */
@Component
public class ReverseStockMovement {

  public static final String OPERATION = "REVERSE_STOCK_MOVEMENT";

  private final InventoryAccess access;
  private final InventoryStore store;
  private final InventoryIdempotency idempotency;

  public ReverseStockMovement(InventoryAccess access, InventoryStore store, InventoryIdempotency idempotency) {
    this.access = access;
    this.store = store;
    this.idempotency = idempotency;
  }

  public Created<MovementView> execute(InventoryRequest request, String idempotencyKey, UUID movementId, String rawReason) {
    String key = InventoryAccess.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      String reason = StockLedger.reason(MovementType.REVERSAL, rawReason);
      String hash = InventoryAccess.fingerprint(OPERATION, tenant.unitId().toString(), movementId.toString(), reason);
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof InventoryIdempotency.Mismatch) {
        throw InventoryFailure.idempotencyConflict();
      }
      if (claim instanceof InventoryIdempotency.Replay replay) {
        MovementView view = store.movement(tenant.organizationId(), tenant.unitId(), replay.resourceId())
            .orElseThrow(InventoryFailure::idempotencyConflict);
        return new Created<>(view, true);
      }
      MovementRecord original = store.movementRecord(tenant.organizationId(), tenant.unitId(), movementId)
          .orElseThrow(InventoryFailure::movementNotFound);
      StockItem item = store.item(tenant.organizationId(), original.ingredientId())
          .orElseThrow(InventoryFailure::movementNotFound);
      BigDecimal onHand = store.lockBalance(tenant.organizationId(), tenant.unitId(), item.id(), now);
      if (store.reversed(tenant.organizationId(), tenant.unitId(), original.id())) {
        throw InventoryRuleViolation.alreadyReversed();
      }
      StockLedger.Entry entry = StockLedger.reverse(original.type(), original.delta(), onHand);
      UUID id = UUID.randomUUID();
      store.insertMovement(new NewMovement(id, tenant.organizationId(), tenant.unitId(), item.id(), MovementType.REVERSAL,
          entry.delta().abs(), item.dimension().canonicalUnit(), entry.delta(), entry.balanceAfter(), reason,
          original.id(), tenant.profileId(), tenant.correlationId(), now));
      store.updateBalance(tenant.organizationId(), tenant.unitId(), item.id(), entry.balanceAfter(), now);
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, id, 201);
      return new Created<>(store.movement(tenant.organizationId(), tenant.unitId(), id).orElseThrow(), false);
    });
  }
}
