package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Candidate;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuQuery;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuSummary;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Placement;
import dev.emilabs.brasea.operations.menu.application.MenuViews;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Consultas do cardápio. Preço efetivo e visibilidade são decididos no servidor. */
@Component
public class QueryMenu {

  public static final int CANDIDATE_LIMIT = 100;

  private final MenuAccess access;
  private final MenuStore menus;

  public QueryMenu(MenuAccess access, MenuStore menus) {
    this.access = access;
    this.menus = menus;
  }

  public MenuView menu(MenuRequest request, MenuQuery query) {
    return access.read(request, tenant -> MenuViews.of(tenant.unitId(),
        menus.version(tenant.organizationId(), tenant.unitId()),
        menus.items(tenant.organizationId(), tenant.unitId(), query)));
  }

  public MenuSummary summary(MenuRequest request) {
    return access.read(request, tenant -> menus.summary(tenant.organizationId(), tenant.unitId()));
  }

  public List<Candidate> candidates(MenuRequest request, String search) {
    return access.readForManagement(request,
        tenant -> menus.candidates(tenant.organizationId(), tenant.unitId(), search, CANDIDATE_LIMIT));
  }

  public List<Placement> placements(MenuRequest request, UUID productId) {
    return access.readAcrossUnits(request,
        tenant -> menus.placements(tenant.organizationId(), tenant.unitId(), productId));
  }
}
