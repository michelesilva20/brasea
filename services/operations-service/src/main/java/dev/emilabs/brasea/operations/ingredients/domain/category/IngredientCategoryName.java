package dev.emilabs.brasea.operations.ingredients.domain.category;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;

/** Nome de categoria de ingredientes: 2 a 80 caracteres; chave normalizada única por organização. */
public record IngredientCategoryName(String value) {

  public static final int MIN = 2;
  public static final int MAX = 80;

  public IngredientCategoryName {
    value = IngredientText.singleLine(value, MIN, MAX, "O nome da categoria", IngredientRuleViolation::category);
  }

  public String key() {
    return IngredientText.key(value);
  }
}
