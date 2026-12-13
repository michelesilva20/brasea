package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuQuery;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuView;
import dev.emilabs.brasea.operations.menu.application.MenuViews;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.MenuOrder;
import java.time.Instant;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Define a ordem das seções e dos itens (menu.manage) com If-Match na versão do cardápio. A
 * ordem precisa cobrir exatamente a estrutura visível atual; a versão sobe uma vez.
 */
@Component
public class ReorderMenu {

  private static final MenuQuery ALL = new MenuQuery(null, null, null);

  private final MenuAccess access;
  private final MenuStore menus;
  private final MenuAuditLog audit;

  public ReorderMenu(MenuAccess access, MenuStore menus, MenuAuditLog audit) {
    this.access = access;
    this.menus = menus;
    this.audit = audit;
  }

  public MenuView execute(MenuRequest request, Long expectedVersion, MenuOrder order) {
    if (expectedVersion == null) {
      throw MenuFailure.versionRequired();
    }
    return access.manage(request, tenant -> {
      UUID org = tenant.organizationId();
      UUID unit = tenant.unitId();
      Instant now = access.now();
      long version = menus.lockMenu(org, unit, now);
      if (version != expectedVersion) {
        throw MenuFailure.versionConflict();
      }
      Map<UUID, Set<UUID>> current = new LinkedHashMap<>();
      for (MenuItemView item : menus.items(org, unit, ALL)) {
        current.computeIfAbsent(item.categoryId(), id -> new HashSet<>()).add(item.id());
      }
      order.requireMatches(current);
      menus.reorder(org, unit, order.sectionPositions(), order.itemPositions(), now);
      menus.bumpMenu(org, unit, version + 1, now);
      audit.record(MenuAccess.audit(tenant, "MENU", unit, "MENU_REORDERED", Set.of("sections", "items"), now));
      List<MenuItemView> items = menus.items(org, unit, ALL);
      return MenuViews.of(unit, version + 1, items);
    });
  }
}
