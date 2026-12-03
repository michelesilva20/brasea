package dev.emilabs.brasea.operations.ingredients.domain.shared;

import java.util.function.Function;

/** Status comum de ingrediente e categoria de ingredientes. Não há exclusão física. */
public enum IngredientStatus {
  ACTIVE,
  ARCHIVED;

  public static IngredientStatus parse(String value, Function<String, IngredientRuleViolation> error) {
    if (value != null) {
      for (IngredientStatus status : values()) {
        if (status.name().equals(value)) {
          return status;
        }
      }
    }
    throw error.apply("Status inválido.");
  }
}
