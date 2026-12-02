package dev.emilabs.brasea.operations.catalog.domain.category;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;

/** Nome de categoria: 2 a 80 caracteres; a chave normalizada é única por organização. */
public record CategoryName(String value) {

  public static final int MIN = 2;
  public static final int MAX = 80;

  public CategoryName {
    value = CatalogText.singleLine(value, MIN, MAX, "O nome da categoria", CatalogRuleViolation::category);
  }

  public String key() {
    return CatalogText.key(value);
  }
}
