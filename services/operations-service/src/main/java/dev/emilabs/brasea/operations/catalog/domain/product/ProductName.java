package dev.emilabs.brasea.operations.catalog.domain.product;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;

/** Nome comercial do produto: 2 a 120 caracteres, linha única normalizada. */
public record ProductName(String value) {

  public static final int MIN = 2;
  public static final int MAX = 120;

  public ProductName {
    value = CatalogText.singleLine(value, MIN, MAX, "O nome do produto", CatalogRuleViolation::product);
  }
}
