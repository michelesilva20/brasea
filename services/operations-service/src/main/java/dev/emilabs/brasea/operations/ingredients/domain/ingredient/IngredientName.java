package dev.emilabs.brasea.operations.ingredients.domain.ingredient;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;

/** Nome do ingrediente: 2 a 120 caracteres; a chave normalizada é única por organização. */
public record IngredientName(String value) {

  public static final int MIN = 2;
  public static final int MAX = 120;

  public IngredientName {
    value = IngredientText.singleLine(value, MIN, MAX, "O nome do ingrediente", IngredientRuleViolation::ingredient);
  }

  public String key() {
    return IngredientText.key(value);
  }
}
