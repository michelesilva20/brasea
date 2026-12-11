package dev.emilabs.brasea.operations.menu.domain;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.math.BigDecimal;

/**
 * Preço do item no cardápio (P3). Sem preço da unidade, vale o preço base do catálogo e
 * acompanha suas mudanças; com preço da unidade, vale o da unidade. A regra de valor (BRL, 0,01
 * a 999.999,99, até duas casas, sem arredondamento) é a do catálogo ({@link Money}).
 */
public record MenuPrice(Money effective, PriceSource source) {

  public static MenuPrice of(Money unitPrice, Money catalogPrice) {
    if (catalogPrice == null) {
      throw new IllegalArgumentException("Preço do catálogo ausente.");
    }
    return unitPrice == null ? new MenuPrice(catalogPrice, PriceSource.CATALOG) : new MenuPrice(unitPrice, PriceSource.UNIT);
  }

  /** Lê o preço da unidade enviado como texto ("12.50"); recusa com INVALID_PRICE, sem arredondar. */
  public static Money parseUnitPrice(String amount, String currency) {
    try {
      return Money.parse(amount, currency);
    } catch (CatalogRuleViolation violation) {
      throw MenuRuleViolation.invalidPrice(violation.getMessage().replace("preço base", "preço da unidade"));
    }
  }

  /** Valor já gravado (escala 2, BRL), ou nulo. */
  public static Money stored(BigDecimal amount, String currency) {
    return amount == null ? null : new Money(amount, currency == null ? "BRL" : currency.strip());
  }
}
