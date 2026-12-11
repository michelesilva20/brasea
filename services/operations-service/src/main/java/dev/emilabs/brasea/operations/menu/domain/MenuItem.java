package dev.emilabs.brasea.operations.menu.domain;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.util.Objects;
import java.util.UUID;

/**
 * Estado gravado de um item do cardápio da unidade. Cada mudança devolve um item novo com a
 * versão seguinte; mudança sem efeito devolve o mesmo item e não muda a versão.
 */
public record MenuItem(UUID id, UUID productId, Money unitPrice, Availability availability, String pauseReason, long version) {

  public MenuItem {
    Objects.requireNonNull(id);
    Objects.requireNonNull(productId);
    Objects.requireNonNull(availability);
    if (availability == Availability.AVAILABLE && pauseReason != null) {
      throw MenuRuleViolation.validation("Item disponível não tem motivo de pausa.");
    }
  }

  public static MenuItem added(UUID id, UUID productId) {
    return new MenuItem(id, productId, null, Availability.AVAILABLE, null, 0);
  }

  /** Nulo volta ao preço do catálogo. */
  public MenuItem withUnitPrice(Money price) {
    boolean same = price == null ? unitPrice == null : price.sameAs(unitPrice);
    return same ? this : new MenuItem(id, productId, price, availability, pauseReason, version + 1);
  }

  public MenuItem pause(String reason) {
    String normalized = PauseReason.normalize(reason);
    if (availability == Availability.PAUSED && Objects.equals(pauseReason, normalized)) {
      return this;
    }
    return new MenuItem(id, productId, unitPrice, Availability.PAUSED, normalized, version + 1);
  }

  public MenuItem resume() {
    if (availability == Availability.AVAILABLE) {
      return this;
    }
    return new MenuItem(id, productId, unitPrice, Availability.AVAILABLE, null, version + 1);
  }
}
