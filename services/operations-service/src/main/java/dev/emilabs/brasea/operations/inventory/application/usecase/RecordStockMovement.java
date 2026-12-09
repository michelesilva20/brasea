package dev.emilabs.brasea.operations.inventory.application.usecase;

import dev.emilabs.brasea.operations.inventory.application.InventoryAccess;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Created;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventoryRequest;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.NewMovement;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.StockItem;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryIdempotency;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryStore;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import dev.emilabs.brasea.operations.inventory.domain.StockLedger;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Registra uma movimentação e atualiza o saldo na mesma transação. A linha de saldo é
 * bloqueada (FOR UPDATE) antes do cálculo: movimentações simultâneas do mesmo ingrediente na
 * mesma unidade são serializadas e o saldo nunca fica negativo. Cada movimentação toca um só
 * saldo, então não há ordem de bloqueio a combinar. A repetição idempotente acontece depois
 * de nova autorização e antes das regras que dependem do saldo.
 */
@Component
public class RecordStockMovement {

  public static final String OPERATION = "RECORD_STOCK_MOVEMENT";

  public record Command(UUID ingredientId, String type, String quantity, String unit, String reason) {}

  private final InventoryAccess access;
  private final InventoryStore store;
  private final InventoryIdempotency idempotency;

  public RecordStockMovement(InventoryAccess access, InventoryStore store, InventoryIdempotency idempotency) {
    this.access = access;
    this.store = store;
    this.idempotency = idempotency;
  }

  public Created<MovementView> execute(InventoryRequest request, String idempotencyKey, Command command) {
    String key = InventoryAccess.requireIdempotencyKey(idempotencyKey);
    MovementType type = MovementType.parseRecordable(command.type());
    return access.record(request, type, tenant -> {
      if (command.ingredientId() == null) {
        throw InventoryFailure.ingredientNotFound();
      }
      StockItem item = store.item(tenant.organizationId(), command.ingredientId())
          .orElseThrow(InventoryFailure::ingredientNotFound);
      var unit = StockLedger.unit(command.unit());
      BigDecimal amount = StockLedger.quantity(command.quantity());
      BigDecimal canonical = StockLedger.canonical(amount, unit, item.dimension());
      String reason = StockLedger.reason(type, command.reason());
      String hash = InventoryAccess.fingerprint(OPERATION, tenant.unitId().toString(), item.id().toString(), type.name(),
          StockLedger.normalize(amount).toPlainString(), unit.name(), reason);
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
      StockLedger.requireAccepts(type, item.archived());
      BigDecimal onHand = store.lockBalance(tenant.organizationId(), tenant.unitId(), item.id(), now);
      StockLedger.Entry entry = StockLedger.record(type, onHand, canonical);
      UUID id = UUID.randomUUID();
      store.insertMovement(new NewMovement(id, tenant.organizationId(), tenant.unitId(), item.id(), type,
          StockLedger.normalize(amount), unit, entry.delta(), entry.balanceAfter(), reason, null, tenant.profileId(),
          tenant.correlationId(), now));
      store.updateBalance(tenant.organizationId(), tenant.unitId(), item.id(), entry.balanceAfter(), now);
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, id, 201);
      return new Created<>(store.movement(tenant.organizationId(), tenant.unitId(), id).orElseThrow(), false);
    });
  }
}
