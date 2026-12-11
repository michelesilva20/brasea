package dev.emilabs.brasea.identity.membership.domain;

import java.util.EnumSet;
import java.util.Set;

public final class RolePermissions {

  private static final Set<BusinessPermission> OWNER = EnumSet.of(
      BusinessPermission.ORGANIZATION_READ,
      BusinessPermission.ORGANIZATION_UPDATE,
      BusinessPermission.UNIT_READ,
      BusinessPermission.UNIT_CREATE,
      BusinessPermission.UNIT_UPDATE,
      BusinessPermission.MEMBERSHIP_READ,
      BusinessPermission.MEMBERSHIP_ASSIGN,
      BusinessPermission.MEMBERSHIP_UPDATE,
      BusinessPermission.MEMBERSHIP_SUSPEND,
      BusinessPermission.CONTEXT_READ,
      BusinessPermission.MANAGEMENT_ACCESS,
      BusinessPermission.CATALOG_READ,
      BusinessPermission.CATALOG_MANAGE,
      BusinessPermission.INGREDIENTS_READ,
      BusinessPermission.INGREDIENTS_MANAGE,
      BusinessPermission.INVENTORY_READ,
      BusinessPermission.INVENTORY_MANAGE,
      BusinessPermission.INVENTORY_COUNT,
      BusinessPermission.RECIPES_READ,
      BusinessPermission.RECIPES_MANAGE,
      BusinessPermission.COSTS_READ,
      BusinessPermission.COSTS_MANAGE,
      BusinessPermission.MENU_READ,
      BusinessPermission.MENU_MANAGE,
      BusinessPermission.MENU_AVAILABILITY,
      BusinessPermission.POS_ACCESS,
      BusinessPermission.KITCHEN_ACCESS,
      BusinessPermission.ANALYTICS_READ,
      BusinessPermission.BLOOM_ACCESS);

  private static final Set<BusinessPermission> MANAGER = EnumSet.of(
      BusinessPermission.ORGANIZATION_READ,
      BusinessPermission.UNIT_READ,
      BusinessPermission.MEMBERSHIP_READ,
      BusinessPermission.CONTEXT_READ,
      BusinessPermission.MANAGEMENT_ACCESS,
      BusinessPermission.CATALOG_READ,
      BusinessPermission.INGREDIENTS_READ,
      BusinessPermission.INVENTORY_READ,
      BusinessPermission.INVENTORY_COUNT,
      BusinessPermission.RECIPES_READ,
      BusinessPermission.COSTS_READ,
      BusinessPermission.MENU_READ,
      BusinessPermission.MENU_AVAILABILITY,
      BusinessPermission.ANALYTICS_READ);

  private static final Set<BusinessPermission> CASHIER = EnumSet.of(
      BusinessPermission.UNIT_READ,
      BusinessPermission.CONTEXT_READ,
      BusinessPermission.POS_ACCESS);

  private static final Set<BusinessPermission> KITCHEN = EnumSet.of(
      BusinessPermission.UNIT_READ,
      BusinessPermission.CONTEXT_READ,
      BusinessPermission.KITCHEN_ACCESS,
      BusinessPermission.RECIPES_READ);

  private RolePermissions() {}

  public static Set<BusinessPermission> granted(MembershipRole role, MembershipStatus status) {
    if (role == null || status == null || !status.authorizes()) {
      return Set.of();
    }
    return switch (role) {
      case OWNER -> OWNER;
      case MANAGER -> MANAGER;
      case CASHIER -> CASHIER;
      case KITCHEN -> KITCHEN;
    };
  }

  public static boolean allows(MembershipRole role, MembershipStatus status, BusinessPermission permission) {
    return granted(role, status).contains(permission);
  }

  public static AccessScope scope(MembershipRole role) {
    return role == MembershipRole.OWNER ? AccessScope.ORGANIZATION : AccessScope.UNIT;
  }
}
