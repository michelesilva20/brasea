package dev.emilabs.brasea.operations.inventory.application.usecase;

import dev.emilabs.brasea.operations.inventory.application.InventoryAccess;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventoryRequest;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventorySummary;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Page;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryStore;
import java.time.Duration;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Leituras do estoque da unidade (inventory.read). Totais contados no banco, nunca estimados. */
@Component
public class QueryInventory {

  private static final Duration RECENT = Duration.ofDays(7);

  private final InventoryAccess access;
  private final InventoryStore store;

  public QueryInventory(InventoryAccess access, InventoryStore store) {
    this.access = access;
    this.store = store;
  }

  public Page<BalanceView> balances(InventoryRequest request, BalanceQuery query) {
    return access.read(request, tenant -> store.balances(tenant.organizationId(), tenant.unitId(), query));
  }

  public BalanceView balance(InventoryRequest request, UUID ingredientId) {
    return access.read(request, tenant -> store.balance(tenant.organizationId(), tenant.unitId(), ingredientId)
        .orElseThrow(InventoryFailure::ingredientNotFound));
  }

  public InventorySummary summary(InventoryRequest request) {
    return access.read(request, tenant -> store.summary(tenant.organizationId(), tenant.unitId(), access.now().minus(RECENT)));
  }

  public Page<MovementView> movements(InventoryRequest request, MovementQuery query) {
    if (query.from() != null && query.to() != null && !query.from().isBefore(query.to())) {
      throw InventoryFailure.invalidQuery("O início do período precisa ser anterior ao fim.");
    }
    return access.read(request, tenant -> store.movements(tenant.organizationId(), tenant.unitId(), query));
  }
}
