package dev.emilabs.brasea.operations.recipes.adapter.out.persistence;

import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.domain.RecipeRuleViolation;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;

/**
 * Traduz violações de constraint e gatilhos do PostgreSQL para códigos de fichas técnicas.
 * Nunca devolve texto SQL ao cliente.
 */
final class RecipeSqlErrors {

  private RecipeSqlErrors() {}

  static RuntimeException translate(DataAccessException exception) {
    String state = null;
    String message = "";
    Throwable current = exception;
    while (current != null) {
      if (current instanceof SQLException sql) {
        state = sql.getSQLState();
        message = sql.getMessage() == null ? "" : sql.getMessage();
        break;
      }
      current = current.getCause();
    }
    if ("23505".equals(state)) {
      if (message.contains("recipes_name_unique")) {
        return RecipeFailure.nameConflict();
      }
      if (message.contains("recipes_product_active_unique")) {
        return RecipeFailure.productAlreadyHasRecipe();
      }
      if (message.contains("recipe_versions_pkey")) {
        return RecipeFailure.versionConflict();
      }
      if (message.contains("ingredient_unique")) {
        return RecipeRuleViolation.duplicateIngredient();
      }
    }
    if ("23503".equals(state)) {
      if (message.contains("recipes_product_fk")) {
        return RecipeFailure.productNotFound();
      }
      if (message.contains("items_ingredient_fk")) {
        return RecipeFailure.ingredientNotFound();
      }
    }
    if ("P0001".equals(state)) {
      if (message.contains("PRODUCT_NOT_FOUND")) {
        return RecipeFailure.productNotFound();
      }
      if (message.contains("PRODUCT_ARCHIVED")) {
        return RecipeRuleViolation.productArchived();
      }
      if (message.contains("INGREDIENT_NOT_FOUND")) {
        return RecipeFailure.ingredientNotFound();
      }
      if (message.contains("INGREDIENT_ARCHIVED")) {
        return RecipeRuleViolation.ingredientArchived();
      }
      if (message.contains("INCOMPATIBLE_UNIT")) {
        return RecipeRuleViolation.incompatibleUnit("A unidade não pertence à dimensão do ingrediente.");
      }
    }
    return exception;
  }

  /** Escapa curingas de LIKE. O termo sempre segue como parâmetro, nunca concatenado no SQL. */
  static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
