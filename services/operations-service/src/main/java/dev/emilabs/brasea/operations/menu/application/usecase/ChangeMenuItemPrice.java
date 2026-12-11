package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.LockedItem;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import dev.emilabs.brasea.operations.menu.domain.MenuPrice;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Define o preço da unidade ou volta ao preço do catálogo (menu.manage), com If-Match na versão
 * do item. Preço igual ao atual não muda a versão nem grava auditoria. Vale na hora (P6).
 */
@Component
public class ChangeMenuItemPrice {

  /** clear = true volta ao preço do catálogo; amount e currency são ignorados. */
  public record Command(boolean clear, String amount, String currency) {}

  private final MenuAccess access;
  private final MenuStore menus;
  private final MenuAuditLog audit;

  public ChangeMenuItemPrice(MenuAccess access, MenuStore menus, MenuAuditLog audit) {
    this.access = access;
    this.menus = menus;
    this.audit = audit;
  }

  public MenuItemView execute(MenuRequest request, UUID itemId, Long expectedVersion, Command command) {
    if (expectedVersion == null) {
      throw MenuFailure.versionRequired();
    }
    Money price = command.clear() ? null : MenuPrice.parseUnitPrice(command.amount(), command.currency());
    return access.manage(request, tenant -> {
      UUID org = tenant.organizationId();
      UUID unit = tenant.unitId();
      MenuItem item = menus.lock(org, unit, itemId).filter(LockedItem::visible).map(LockedItem::item)
          .orElseThrow(MenuFailure::itemNotFound);
      if (item.version() != expectedVersion) {
        throw MenuFailure.versionConflict();
      }
      MenuItem changed = item.withUnitPrice(price);
      if (changed != item) {
        Instant now = access.now();
        menus.update(org, unit, changed, now);
        audit.record(MenuAccess.audit(tenant, "MENU_ITEM", itemId, "MENU_ITEM_PRICE_CHANGED", Set.of("unitPrice"), now));
      }
      return menus.item(org, unit, itemId).orElseThrow(MenuFailure::itemNotFound);
    });
  }
}
