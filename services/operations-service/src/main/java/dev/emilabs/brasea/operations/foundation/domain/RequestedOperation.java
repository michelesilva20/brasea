package dev.emilabs.brasea.operations.foundation.domain;

import java.util.Set;
import java.util.UUID;

/**
 * Operação pedida ao Identity. Somente permissões conhecidas pelo operations-service seguem
 * para a decisão; qualquer outra é recusada antes da chamada (fail-closed).
 */
public record RequestedOperation(UUID organizationId, UUID unitId, String permission) {

  public static final String FOUNDATION_PERMISSION = "catalog.read";
  public static final String CATALOG_READ = "catalog.read";
  public static final String CATALOG_MANAGE = "catalog.manage";
  /** Matriz técnica 2026.12.03 (ENG-015). catalog.* e inventory.* não autorizam ingredientes. */
  public static final String INGREDIENTS_READ = "ingredients.read";
  public static final String INGREDIENTS_MANAGE = "ingredients.manage";
  /** Matriz técnica 2026.12.08 (ENG-016). inventory.count grava só contagem e perda. */
  public static final String INVENTORY_READ = "inventory.read";
  public static final String INVENTORY_MANAGE = "inventory.manage";
  public static final String INVENTORY_COUNT = "inventory.count";
  /** Matriz técnica 2026.12.09 (ENG-017). KITCHEN lê fichas técnicas; só OWNER gerencia. */
  public static final String RECIPES_READ = "recipes.read";
  public static final String RECIPES_MANAGE = "recipes.manage";
  /** Matriz técnica 2026.12.10 (ENG-018). MANAGER lê custos; só OWNER registra. */
  public static final String COSTS_READ = "costs.read";
  public static final String COSTS_MANAGE = "costs.manage";
  /** Matriz técnica 2026.12.11 (ENG-019). MANAGER lê e pausa itens na unidade; só OWNER monta o cardápio. */
  public static final String MENU_READ = "menu.read";
  public static final String MENU_MANAGE = "menu.manage";
  public static final String MENU_AVAILABILITY = "menu.availability";
  private static final Set<String> KNOWN = Set.of(CATALOG_READ, CATALOG_MANAGE, INGREDIENTS_READ, INGREDIENTS_MANAGE,
      INVENTORY_READ, INVENTORY_MANAGE, INVENTORY_COUNT, RECIPES_READ, RECIPES_MANAGE, COSTS_READ,
      COSTS_MANAGE, MENU_READ, MENU_MANAGE, MENU_AVAILABILITY);

  public RequestedOperation {
    if (organizationId == null) {
      throw AuthorizationFailure.contextRequired();
    }
    if (permission == null || permission.isBlank()) {
      permission = FOUNDATION_PERMISSION;
    }
    if (!KNOWN.contains(permission)) {
      throw AuthorizationFailure.denied();
    }
  }
}
