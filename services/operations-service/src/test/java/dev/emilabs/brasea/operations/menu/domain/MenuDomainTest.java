package dev.emilabs.brasea.operations.menu.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class MenuDomainTest {

  private final Money catalog = Money.parse("9.90", "BRL");

  @Test
  void effectivePriceIsTheUnitPriceOrTheCatalogPrice() {
    MenuPrice fromCatalog = MenuPrice.of(null, catalog);
    assertThat(fromCatalog.source()).isEqualTo(PriceSource.CATALOG);
    assertThat(fromCatalog.effective().plain()).isEqualTo("9.90");
    MenuPrice fromUnit = MenuPrice.of(MenuPrice.parseUnitPrice("12.5", "BRL"), catalog);
    assertThat(fromUnit.source()).isEqualTo(PriceSource.UNIT);
    assertThat(fromUnit.effective().amount()).isEqualByComparingTo(new BigDecimal("12.50"));
    assertThat(fromUnit.effective().plain()).isEqualTo("12.50");
  }

  @Test
  void unitPriceFollowsTheCatalogRuleWithoutRounding() {
    for (String invalid : new String[] {"12.345", "0", "0.00", "1000000.00", "-1", "1e3", "12,50", null}) {
      assertThatThrownBy(() -> MenuPrice.parseUnitPrice(invalid, "BRL")).as(invalid)
          .isInstanceOfSatisfying(MenuRuleViolation.class, violation -> {
            assertThat(violation.code()).isEqualTo("INVALID_PRICE");
            assertThat(violation.getMessage()).doesNotContain("preço base");
          });
    }
    assertThatThrownBy(() -> MenuPrice.parseUnitPrice("10.00", "USD")).isInstanceOf(MenuRuleViolation.class);
    assertThat(MenuPrice.parseUnitPrice("999999.99", "BRL").plain()).isEqualTo("999999.99");
    assertThat(MenuPrice.parseUnitPrice("0.01", "BRL").plain()).isEqualTo("0.01");
  }

  @Test
  void priceAndAvailabilityChangesBumpTheVersionOnlyWhenSomethingChanges() {
    MenuItem item = MenuItem.added(UUID.randomUUID(), UUID.randomUUID());
    assertThat(item.availability()).isEqualTo(Availability.AVAILABLE);
    assertThat(item.withUnitPrice(null)).isSameAs(item);
    MenuItem priced = item.withUnitPrice(MenuPrice.parseUnitPrice("12", "BRL"));
    assertThat(priced.version()).isEqualTo(1);
    assertThat(priced.withUnitPrice(MenuPrice.parseUnitPrice("12.00", "BRL"))).isSameAs(priced);
    assertThat(priced.withUnitPrice(null).unitPrice()).isNull();

    MenuItem paused = item.pause("  Acabou  ");
    assertThat(paused.availability()).isEqualTo(Availability.PAUSED);
    assertThat(paused.pauseReason()).isEqualTo("Acabou");
    assertThat(paused.pause("Acabou")).isSameAs(paused);
    assertThat(paused.pause("Outro").pauseReason()).isEqualTo("Outro");
    assertThat(paused.pause("   ").pauseReason()).isNull();
    MenuItem resumed = paused.resume();
    assertThat(resumed.availability()).isEqualTo(Availability.AVAILABLE);
    assertThat(resumed.pauseReason()).isNull();
    assertThat(resumed.resume()).isSameAs(resumed);
    assertThatThrownBy(() -> item.pause("x".repeat(121))).isInstanceOf(MenuRuleViolation.class);
    assertThatThrownBy(() -> item.pause("linha\nquebrada")).isInstanceOf(MenuRuleViolation.class);
    assertThat(item.pause("x".repeat(120)).pauseReason()).hasSize(120);
  }

  @Test
  void orderMustCoverEverySectionAndItemExactlyOnce() {
    UUID drinks = UUID.randomUUID();
    UUID dishes = UUID.randomUUID();
    UUID juice = UUID.randomUUID();
    UUID tea = UUID.randomUUID();
    UUID rice = UUID.randomUUID();
    Map<UUID, Set<UUID>> current = Map.of(drinks, Set.of(juice, tea), dishes, Set.of(rice));

    MenuOrder order = new MenuOrder(List.of(
        new MenuOrder.Section(dishes, List.of(rice)), new MenuOrder.Section(drinks, List.of(tea, juice))));
    order.requireMatches(current);
    assertThat(order.sectionPositions()).containsExactly(Map.entry(dishes, 0), Map.entry(drinks, 1));
    assertThat(order.itemPositions()).containsEntry(rice, 0).containsEntry(tea, 0).containsEntry(juice, 1);

    for (MenuOrder invalid : List.of(
        new MenuOrder(List.of(new MenuOrder.Section(drinks, List.of(tea, juice)))),
        new MenuOrder(List.of(new MenuOrder.Section(dishes, List.of(rice)), new MenuOrder.Section(drinks, List.of(tea)))),
        new MenuOrder(List.of(new MenuOrder.Section(dishes, List.of(rice, juice)),
            new MenuOrder.Section(drinks, List.of(tea, juice)))),
        new MenuOrder(List.of(new MenuOrder.Section(dishes, List.of(rice)), new MenuOrder.Section(dishes, List.of(rice)),
            new MenuOrder.Section(drinks, List.of(tea, juice)))),
        new MenuOrder(List.of(new MenuOrder.Section(dishes, List.of(rice)),
            new MenuOrder.Section(drinks, List.of(tea, juice)), new MenuOrder.Section(UUID.randomUUID(), List.of()))))) {
      assertThatThrownBy(() -> invalid.requireMatches(current))
          .isInstanceOfSatisfying(MenuRuleViolation.class, violation -> assertThat(violation.code()).isEqualTo("INVALID_MENU_ORDER"));
    }
    new MenuOrder(List.of()).requireMatches(Map.of());
  }
}
