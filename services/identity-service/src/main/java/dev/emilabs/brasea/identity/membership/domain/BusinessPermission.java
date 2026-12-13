package dev.emilabs.brasea.identity.membership.domain;

/**
 * Catálogo técnico, versão {@code 2026.12.11}. A ENG-015 acrescentou {@code ingredients.read} e
 * {@code ingredients.manage}: extensão mínima e restritiva, porque catalog.* e inventory.* não
 * autorizam a gestão de ingredientes. A ENG-016 acrescentou {@code inventory.count} (OWNER e
 * MANAGER): registrar contagem e perda na unidade, sem ampliar {@code inventory.manage}.
 * A ENG-017 acrescentou {@code recipes.read} (OWNER, MANAGER e KITCHEN: a cozinha consulta as
 * fichas técnicas autorizadas) e {@code recipes.manage} (somente OWNER).
 * A ENG-018 acrescentou {@code costs.read} (OWNER e MANAGER) e {@code costs.manage} (somente
 * OWNER): custo é dado sensível e recipes.read não o autoriza.
 * A ENG-019 acrescentou {@code menu.read} (OWNER e MANAGER), {@code menu.manage} (somente OWNER:
 * incluir, remover, preço da unidade e ordem) e {@code menu.availability} (OWNER e MANAGER:
 * pausar e reativar item na unidade). CASHIER e KITCHEN não acessam o cardápio nesta versão.
 * A matriz oficial de produto não foi recuperada. Isto não é uma decisão estratégica nova.
 */
public enum BusinessPermission {
  ORGANIZATION_READ("organization.read"),
  ORGANIZATION_UPDATE("organization.update"),
  UNIT_READ("unit.read"),
  UNIT_CREATE("unit.create"),
  UNIT_UPDATE("unit.update"),
  MEMBERSHIP_READ("membership.read"),
  MEMBERSHIP_ASSIGN("membership.assign"),
  MEMBERSHIP_UPDATE("membership.update"),
  MEMBERSHIP_SUSPEND("membership.suspend"),
  CONTEXT_READ("context.read"),
  MANAGEMENT_ACCESS("management.access"),
  CATALOG_READ("catalog.read"),
  CATALOG_MANAGE("catalog.manage"),
  INGREDIENTS_READ("ingredients.read"),
  INGREDIENTS_MANAGE("ingredients.manage"),
  INVENTORY_READ("inventory.read"),
  INVENTORY_MANAGE("inventory.manage"),
  INVENTORY_COUNT("inventory.count"),
  RECIPES_READ("recipes.read"),
  RECIPES_MANAGE("recipes.manage"),
  COSTS_READ("costs.read"),
  COSTS_MANAGE("costs.manage"),
  MENU_READ("menu.read"),
  MENU_MANAGE("menu.manage"),
  MENU_AVAILABILITY("menu.availability"),
  POS_ACCESS("pos.access"),
  KITCHEN_ACCESS("kitchen.access"),
  ANALYTICS_READ("analytics.read"),
  BLOOM_ACCESS("bloom.access");

  public static final String CATALOG_VERSION = "2026.12.11";

  private final String code;

  BusinessPermission(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }
}
