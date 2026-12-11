package dev.emilabs.brasea.operations.menu.application.usecase;

import dev.emilabs.brasea.operations.menu.application.MenuAccess;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.MenuModels.ProductRef;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Result;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuAuditLog;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuIdempotency;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import dev.emilabs.brasea.operations.menu.domain.MenuRuleViolation;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Inclui produtos no cardápio da unidade (menu.manage), tudo ou nada. Só produto ativo, em
 * categoria ativa e fora do cardápio; ficha técnica não é exigida (P4). Cada item entra no fim
 * da sua seção, disponível e com o preço do catálogo. O cardápio é criado vazio na primeira
 * escrita (P1) e sua versão sobe uma vez.
 */
@Component
public class AddMenuItems {

  public static final String OPERATION = "ADD_MENU_ITEMS";
  public static final int MAX_PRODUCTS = 50;

  private final MenuAccess access;
  private final MenuStore menus;
  private final MenuAuditLog audit;
  private final MenuIdempotency idempotency;

  public AddMenuItems(MenuAccess access, MenuStore menus, MenuAuditLog audit, MenuIdempotency idempotency) {
    this.access = access;
    this.menus = menus;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Result<List<MenuItemView>> execute(MenuRequest request, String idempotencyKey, List<UUID> productIds) {
    String key = MenuAccess.requireIdempotencyKey(idempotencyKey);
    List<UUID> products = validate(productIds);
    return access.manage(request, tenant -> {
      UUID org = tenant.organizationId();
      UUID unit = tenant.unitId();
      List<String> fields = new ArrayList<>();
      fields.add(unit.toString());
      products.stream().map(UUID::toString).sorted().forEach(fields::add);
      String hash = MenuAccess.fingerprint(OPERATION, fields.toArray(String[]::new));
      Instant now = access.now();
      var claim = idempotency.claim(org, tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof MenuIdempotency.Mismatch) {
        throw MenuFailure.idempotencyConflict();
      }
      if (claim instanceof MenuIdempotency.Replay) {
        return new Result<>(menus.itemsOfProducts(org, unit, products), true);
      }
      Map<UUID, ProductRef> found = menus.products(org, products);
      for (UUID id : products) {
        ProductRef product = found.get(id);
        if (product == null) {
          throw MenuFailure.productNotFound();
        }
        if (product.archived()) {
          throw MenuRuleViolation.productArchived();
        }
        if (product.categoryArchived()) {
          throw MenuRuleViolation.categoryArchived();
        }
      }
      if (!menus.productsOnMenu(org, unit, products).isEmpty()) {
        throw MenuRuleViolation.alreadyOnMenu();
      }
      long version = menus.lockMenu(org, unit, now);
      UUID first = null;
      for (UUID id : products) {
        UUID category = found.get(id).categoryId();
        menus.ensureSection(org, unit, category, now);
        MenuItem item = MenuItem.added(UUID.randomUUID(), id);
        menus.insert(org, unit, item, menus.nextPosition(org, unit, category), now);
        audit.record(MenuAccess.audit(tenant, "MENU_ITEM", item.id(), "MENU_ITEM_ADDED",
            Set.of("productId", "position", "availability"), now));
        if (first == null) {
          first = item.id();
        }
      }
      menus.bumpMenu(org, unit, version + 1, now);
      idempotency.complete(org, tenant.profileId(), OPERATION, key, first, 201);
      return new Result<>(menus.itemsOfProducts(org, unit, products), false);
    });
  }

  private static List<UUID> validate(List<UUID> productIds) {
    if (productIds == null || productIds.isEmpty()) {
      throw MenuRuleViolation.validation("Informe ao menos um produto.");
    }
    if (productIds.size() > MAX_PRODUCTS) {
      throw MenuRuleViolation.validation("Inclua até " + MAX_PRODUCTS + " produtos por vez.");
    }
    Set<UUID> unique = new LinkedHashSet<>();
    for (UUID id : productIds) {
      if (id == null || !unique.add(id)) {
        throw MenuRuleViolation.validation("A lista de produtos tem item vazio ou repetido.");
      }
    }
    return List.copyOf(unique);
  }
}
