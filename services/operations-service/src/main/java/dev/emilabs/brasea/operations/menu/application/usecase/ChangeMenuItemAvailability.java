package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.LockedItem;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Result;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuIdempotency;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import dev.emilabs.brasea.operations.menu.domain.PauseReason;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Pausa ou reativa um item na unidade (menu.availability: OWNER e MANAGER na unidade
 * atribuída). Manual, sem estoque (P5). Estado igual ao pedido não muda a versão.
 */
@Component
public class ChangeMenuItemAvailability {

  public static final String PAUSE = "PAUSE_MENU_ITEM";
  public static final String RESUME = "RESUME_MENU_ITEM";

  private final MenuAccess access;
  private final MenuStore menus;
  private final MenuAuditLog audit;
  private final MenuIdempotency idempotency;

  public ChangeMenuItemAvailability(
      MenuAccess access, MenuStore menus, MenuAuditLog audit, MenuIdempotency idempotency) {
    this.access = access;
    this.menus = menus;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Result<MenuItemView> pause(MenuRequest request, UUID itemId, String idempotencyKey, String reason) {
    String normalized = PauseReason.normalize(reason);
    return change(request, itemId, idempotencyKey, PAUSE, normalized);
  }

  public Result<MenuItemView> resume(MenuRequest request, UUID itemId, String idempotencyKey) {
    return change(request, itemId, idempotencyKey, RESUME, null);
  }

  private Result<MenuItemView> change(
      MenuRequest request, UUID itemId, String idempotencyKey, String operation, String reason) {
    String key = MenuAccess.requireIdempotencyKey(idempotencyKey);
    return access.availability(request, tenant -> {
      UUID org = tenant.organizationId();
      UUID unit = tenant.unitId();
      String hash = MenuAccess.fingerprint(operation, unit.toString(), itemId.toString(), reason);
      Instant now = access.now();
      var claim = idempotency.claim(org, tenant.profileId(), operation, key, hash, now);
      if (claim instanceof MenuIdempotency.Mismatch) {
        throw MenuFailure.idempotencyConflict();
      }
      if (claim instanceof MenuIdempotency.Replay) {
        return new Result<>(menus.item(org, unit, itemId).orElseThrow(MenuFailure::itemNotFound), true);
      }
      MenuItem item = menus.lock(org, unit, itemId).filter(LockedItem::visible).map(LockedItem::item)
          .orElseThrow(MenuFailure::itemNotFound);
      MenuItem changed = PAUSE.equals(operation) ? item.pause(reason) : item.resume();
      if (changed != item) {
        menus.update(org, unit, changed, now);
        audit.record(MenuAccess.audit(tenant, "MENU_ITEM", itemId,
            PAUSE.equals(operation) ? "MENU_ITEM_PAUSED" : "MENU_ITEM_RESUMED",
            Set.of("availability", "pauseReason"), now));
      }
      idempotency.complete(org, tenant.profileId(), operation, key, itemId, 200);
      return new Result<>(menus.item(org, unit, itemId).orElseThrow(MenuFailure::itemNotFound), false);
    });
  }
}
