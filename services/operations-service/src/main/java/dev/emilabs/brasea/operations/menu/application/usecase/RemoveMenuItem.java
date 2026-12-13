package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.LockedItem;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuIdempotency;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Retira o item do cardápio (menu.manage). Remoção lógica: a linha fica para a auditoria e o
 * produto pode voltar como item novo. Bloqueia o cardápio antes do item, na mesma ordem da
 * inclusão e da reordenação, para não haver espera circular.
 */
@Component
public class RemoveMenuItem {

  public static final String OPERATION = "REMOVE_MENU_ITEM";

  private final MenuAccess access;
  private final MenuStore menus;
  private final MenuAuditLog audit;
  private final MenuIdempotency idempotency;

  public RemoveMenuItem(MenuAccess access, MenuStore menus, MenuAuditLog audit, MenuIdempotency idempotency) {
    this.access = access;
    this.menus = menus;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  /** Verdadeiro quando é repetição idempotente. */
  public boolean execute(MenuRequest request, UUID itemId, String idempotencyKey) {
    String key = MenuAccess.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      UUID org = tenant.organizationId();
      UUID unit = tenant.unitId();
      String hash = MenuAccess.fingerprint(OPERATION, unit.toString(), itemId.toString());
      Instant now = access.now();
      var claim = idempotency.claim(org, tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof MenuIdempotency.Mismatch) {
        throw MenuFailure.idempotencyConflict();
      }
      if (claim instanceof MenuIdempotency.Replay) {
        return true;
      }
      long version = menus.lockMenu(org, unit, now);
      MenuItem item = menus.lock(org, unit, itemId).filter(LockedItem::visible).map(LockedItem::item)
          .orElseThrow(MenuFailure::itemNotFound);
      menus.remove(org, unit, itemId, item.version() + 1, now);
      menus.bumpMenu(org, unit, version + 1, now);
      audit.record(MenuAccess.audit(tenant, "MENU_ITEM", itemId, "MENU_ITEM_REMOVED", Set.of("removed"), now));
      idempotency.complete(org, tenant.profileId(), OPERATION, key, itemId, 204);
      return false;
    });
  }
}
