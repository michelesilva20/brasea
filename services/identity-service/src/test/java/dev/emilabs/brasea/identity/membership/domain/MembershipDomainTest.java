package dev.emilabs.brasea.identity.membership.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MembershipDomainTest {

  private final Instant now = Instant.parse("2026-11-30T18:00:00Z");
  private final UUID organizationId = UUID.randomUUID();
  private final UUID profileId = UUID.randomUUID();

  @Test
  void ownerStartsActiveAndCannotChangeThroughTheCommonFlow() {
    Membership owner = Membership.owner(UUID.randomUUID(), organizationId, profileId, now);
    assertThat(owner.activeOwner()).isTrue();
    assertThat(owner.version()).isZero();
    assertThat(RolePermissions.scope(owner.role())).isEqualTo(AccessScope.ORGANIZATION);
    assertThat(RolePermissions.allows(owner.role(), owner.status(), BusinessPermission.MEMBERSHIP_ASSIGN)).isTrue();
    assertThatThrownBy(() -> owner.changeRole(MembershipRole.MANAGER, now)).isInstanceOf(InvalidMembershipException.class);
    assertThatThrownBy(() -> owner.suspend(now)).isInstanceOf(InvalidMembershipException.class);
    assertThatThrownBy(() -> Membership.subordinate(UUID.randomUUID(), organizationId, profileId, MembershipRole.OWNER, now))
        .isInstanceOf(InvalidMembershipException.class);
  }

  @Test
  void subordinateChangesRoleSuspendsAndReactivatesWithoutANoOpVersionBump() {
    Membership cashier = Membership.subordinate(UUID.randomUUID(), organizationId, profileId, MembershipRole.CASHIER, now);
    assertThat(cashier.changeRole(MembershipRole.CASHIER, now.plusSeconds(1))).isSameAs(cashier);
    Membership manager = cashier.changeRole(MembershipRole.MANAGER, now.plusSeconds(2));
    assertThat(manager.role()).isEqualTo(MembershipRole.MANAGER);
    assertThat(manager.version()).isEqualTo(1);
    assertThat(manager.suspend(now.plusSeconds(3)).suspend(now.plusSeconds(4)).status()).isEqualTo(MembershipStatus.SUSPENDED);
    Membership suspended = manager.suspend(now.plusSeconds(3));
    assertThat(suspended.reactivate(now.plusSeconds(5)).status()).isEqualTo(MembershipStatus.ACTIVE);
    assertThatThrownBy(() -> cashier.changeRole(MembershipRole.OWNER, now)).isInstanceOf(InvalidMembershipException.class);
    assertThat(RolePermissions.granted(MembershipRole.CASHIER, MembershipStatus.SUSPENDED)).isEmpty();
    assertThat(RolePermissions.allows(MembershipRole.CASHIER, MembershipStatus.ACTIVE, BusinessPermission.MEMBERSHIP_READ)).isFalse();
    assertThat(RolePermissions.allows(MembershipRole.KITCHEN, MembershipStatus.ACTIVE, BusinessPermission.KITCHEN_ACCESS)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.MEMBERSHIP_ASSIGN)).isFalse();
  }

  @Test
  void ingredientPermissionsAreAMinimalRestrictiveExtension() {
    assertThat(BusinessPermission.CATALOG_VERSION).isEqualTo("2026.12.11");
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_MANAGE)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_MANAGE)).isFalse();
    for (MembershipRole role : new MembershipRole[] {MembershipRole.CASHIER, MembershipRole.KITCHEN}) {
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_READ)).isFalse();
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_MANAGE)).isFalse();
    }
    assertThat(RolePermissions.granted(MembershipRole.MANAGER, MembershipStatus.SUSPENDED)).isEmpty();
  }

  @Test
  void inventoryCountLetsTheManagerCountWithoutWideningInventoryManage() {
    assertThat(BusinessPermission.INVENTORY_COUNT.code()).isEqualTo("inventory.count");
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_COUNT)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_MANAGE)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_COUNT)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_MANAGE)).isFalse();
    for (MembershipRole role : new MembershipRole[] {MembershipRole.CASHIER, MembershipRole.KITCHEN}) {
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_COUNT)).isFalse();
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.INVENTORY_READ)).isFalse();
    }
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.SUSPENDED, BusinessPermission.INVENTORY_COUNT)).isFalse();
  }

  @Test
  void recipePermissionsLetTheKitchenReadAndOnlyTheOwnerManage() {
    assertThat(BusinessPermission.RECIPES_READ.code()).isEqualTo("recipes.read");
    assertThat(BusinessPermission.RECIPES_MANAGE.code()).isEqualTo("recipes.manage");
    for (MembershipRole role : new MembershipRole[] {MembershipRole.OWNER, MembershipRole.MANAGER, MembershipRole.KITCHEN}) {
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.RECIPES_READ)).isTrue();
    }
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.RECIPES_MANAGE)).isTrue();
    for (MembershipRole role : new MembershipRole[] {MembershipRole.MANAGER, MembershipRole.KITCHEN, MembershipRole.CASHIER}) {
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.RECIPES_MANAGE)).isFalse();
    }
    assertThat(RolePermissions.allows(MembershipRole.CASHIER, MembershipStatus.ACTIVE, BusinessPermission.RECIPES_READ)).isFalse();
    assertThat(RolePermissions.allows(MembershipRole.KITCHEN, MembershipStatus.ACTIVE, BusinessPermission.INGREDIENTS_READ)).isFalse();
    assertThat(RolePermissions.allows(MembershipRole.KITCHEN, MembershipStatus.SUSPENDED, BusinessPermission.RECIPES_READ)).isFalse();
  }

  @Test
  void costPermissionsLetTheManagerReadAndOnlyTheOwnerManage() {
    assertThat(BusinessPermission.COSTS_READ.code()).isEqualTo("costs.read");
    assertThat(BusinessPermission.COSTS_MANAGE.code()).isEqualTo("costs.manage");
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.COSTS_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, BusinessPermission.COSTS_MANAGE)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.COSTS_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.COSTS_MANAGE)).isFalse();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.SUSPENDED, BusinessPermission.COSTS_READ)).isFalse();
    for (MembershipRole role : new MembershipRole[] {MembershipRole.KITCHEN, MembershipRole.CASHIER}) {
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.COSTS_READ)).isFalse();
      assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, BusinessPermission.COSTS_MANAGE)).isFalse();
    }
  }

  @Test
  void menuPermissionsLetTheManagerReadAndPauseAndOnlyTheOwnerManage() {
    assertThat(BusinessPermission.MENU_READ.code()).isEqualTo("menu.read");
    assertThat(BusinessPermission.MENU_MANAGE.code()).isEqualTo("menu.manage");
    assertThat(BusinessPermission.MENU_AVAILABILITY.code()).isEqualTo("menu.availability");
    for (BusinessPermission permission : new BusinessPermission[] {
        BusinessPermission.MENU_READ, BusinessPermission.MENU_MANAGE, BusinessPermission.MENU_AVAILABILITY}) {
      assertThat(RolePermissions.allows(MembershipRole.OWNER, MembershipStatus.ACTIVE, permission)).isTrue();
      for (MembershipRole role : new MembershipRole[] {MembershipRole.CASHIER, MembershipRole.KITCHEN}) {
        assertThat(RolePermissions.allows(role, MembershipStatus.ACTIVE, permission)).isFalse();
      }
      assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.SUSPENDED, permission)).isFalse();
    }
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.MENU_READ)).isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.MENU_AVAILABILITY))
        .isTrue();
    assertThat(RolePermissions.allows(MembershipRole.MANAGER, MembershipStatus.ACTIVE, BusinessPermission.MENU_MANAGE)).isFalse();
    assertThat(RolePermissions.scope(MembershipRole.MANAGER)).isEqualTo(AccessScope.UNIT);
  }

  @Test
  void assignmentRequiresTheSameTenantPieces() {
    assertThatThrownBy(() -> new UnitAssignment(null, organizationId, UUID.randomUUID(), now))
        .isInstanceOf(InvalidMembershipException.class);
  }
}
