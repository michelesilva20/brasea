package dev.emilabs.brasea.identity.membership.domain;

/**
 * Catálogo técnico inicial, versão {@code 2026.11.30}.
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
  INVENTORY_READ("inventory.read"),
  INVENTORY_MANAGE("inventory.manage"),
  POS_ACCESS("pos.access"),
  KITCHEN_ACCESS("kitchen.access"),
  ANALYTICS_READ("analytics.read"),
  BLOOM_ACCESS("bloom.access");

  public static final String CATALOG_VERSION = "2026.11.30";

  private final String code;

  BusinessPermission(String code) {
    this.code = code;
  }

  public String code() {
    return code;
  }
}
