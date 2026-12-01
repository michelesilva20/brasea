package dev.emilabs.brasea.operations.catalog.adapter.out.persistence;

import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;

/**
 * Traduz violações de constraint e gatilhos do PostgreSQL para códigos do catálogo.
 * Nunca devolve texto SQL ao cliente.
 */
final class CatalogSqlErrors {

  private CatalogSqlErrors() {}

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
      if (message.contains("products_sku_unique")) {
        return CatalogFailure.skuConflict();
      }
      if (message.contains("product_categories_name_unique")) {
        return CatalogFailure.categoryNameConflict();
      }
    }
    if ("23503".equals(state) && message.contains("products_category_fk")) {
      return CatalogFailure.categoryNotFound();
    }
    if ("P0001".equals(state)) {
      if (message.contains("CATEGORY_IN_USE")) {
        return new CatalogRuleViolation(CatalogRuleViolation.CATEGORY_IN_USE, "A categoria tem produtos ativos.");
      }
      if (message.contains("CATEGORY_ARCHIVED")) {
        return new CatalogRuleViolation(CatalogRuleViolation.CATEGORY_ARCHIVED, "A categoria está arquivada e não recebe produtos.");
      }
      if (message.contains("CATEGORY_NOT_FOUND")) {
        return CatalogFailure.categoryNotFound();
      }
    }
    return exception;
  }
}
