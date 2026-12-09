package dev.emilabs.brasea.operations.inventory.application.port;

import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventorySummary;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementRecord;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.NewMovement;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Page;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.StockItem;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Portas de saída do estoque. Todas executam dentro da transação aberta pelo caso de uso,
 * depois que o contexto autorizado foi estabelecido. As consultas filtram organização e
 * unidade explicitamente e o RLS repete o filtro no banco.
 */
public final class InventoryPorts {

  private InventoryPorts() {}

  public interface InventoryStore {

    /** Ingrediente da organização, ativo ou arquivado. */
    Optional<StockItem> item(UUID organizationId, UUID ingredientId);

    /**
     * Garante a linha de saldo (zero quando nova) e a bloqueia até o fim da transação
     * (SELECT … FOR UPDATE). Devolve o saldo atual na unidade canônica.
     */
    BigDecimal lockBalance(UUID organizationId, UUID unitId, UUID ingredientId, Instant now);

    void updateBalance(UUID organizationId, UUID unitId, UUID ingredientId, BigDecimal onHand, Instant now);

    void insertMovement(NewMovement movement);

    Optional<MovementRecord> movementRecord(UUID organizationId, UUID unitId, UUID movementId);

    boolean reversed(UUID organizationId, UUID unitId, UUID movementId);

    Optional<MovementView> movement(UUID organizationId, UUID unitId, UUID movementId);

    Optional<BalanceView> balance(UUID organizationId, UUID unitId, UUID ingredientId);

    Page<BalanceView> balances(UUID organizationId, UUID unitId, BalanceQuery query);

    Page<MovementView> movements(UUID organizationId, UUID unitId, MovementQuery query);

    InventorySummary summary(UUID organizationId, UUID unitId, Instant since);
  }

  public interface InventoryIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID resourceId) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId, int status);
  }
}
