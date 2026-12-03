package dev.emilabs.brasea.operations.ingredients.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;

/**
 * Traduz violações de constraint e gatilhos do PostgreSQL para códigos de ingredientes.
 * Nunca devolve texto SQL ao cliente.
 */
final class IngredientSqlErrors {

  private IngredientSqlErrors() {}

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
      if (message.contains("ingredients_name_unique")) {
        return IngredientFailure.nameConflict();
      }
      if (message.contains("ingredients_code_unique")) {
        return IngredientFailure.codeConflict();
      }
      if (message.contains("ingredient_categories_name_unique")) {
        return IngredientFailure.categoryNameConflict();
      }
    }
    if ("23503".equals(state) && message.contains("ingredients_category_fk")) {
      return IngredientFailure.categoryNotFound();
    }
    if ("P0001".equals(state)) {
      if (message.contains("INGREDIENT_CATEGORY_IN_USE")) {
        return new IngredientRuleViolation(IngredientRuleViolation.CATEGORY_IN_USE, "A categoria tem ingredientes ativos.");
      }
      if (message.contains("INGREDIENT_CATEGORY_ARCHIVED")) {
        return new IngredientRuleViolation(
            IngredientRuleViolation.CATEGORY_ARCHIVED, "A categoria está arquivada e não recebe ingredientes.");
      }
      if (message.contains("INGREDIENT_CATEGORY_NOT_FOUND")) {
        return IngredientFailure.categoryNotFound();
      }
      if (message.contains("MEASUREMENT_DIMENSION_IMMUTABLE")) {
        return new IngredientRuleViolation(
            IngredientRuleViolation.DIMENSION_IMMUTABLE, "A dimensão de medida não pode mudar depois da criação.");
      }
    }
    return exception;
  }

  /** Escapa curingas de LIKE. O termo sempre segue como parâmetro, nunca concatenado no SQL. */
  static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
