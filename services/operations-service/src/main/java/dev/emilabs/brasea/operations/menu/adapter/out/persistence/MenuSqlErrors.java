package dev.emilabs.brasea.operations.menu.adapter.out.persistence;

import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.domain.MenuRuleViolation;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;

/**
 * Traduz as barreiras do PostgreSQL (UNIQUE, CHECK, gatilhos) para códigos do cardápio. São a
 * segunda linha de defesa: a aplicação recusa antes. Nunca devolve texto SQL ao cliente.
 */
final class MenuSqlErrors {

  private MenuSqlErrors() {}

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
    if ("23505".equals(state) && message.contains("menu_items_product_unique")) {
      return MenuRuleViolation.alreadyOnMenu();
    }
    if ("23514".equals(state) && message.contains("menu_items_price_check")) {
      return MenuRuleViolation.invalidPrice("O preço da unidade está fora da faixa permitida.");
    }
    if ("23503".equals(state) && message.contains("menu_items_product_fk")) {
      return MenuFailure.productNotFound();
    }
    if ("P0001".equals(state)) {
      if (message.contains("PRODUCT_NOT_FOUND")) {
        return MenuFailure.productNotFound();
      }
      if (message.contains("PRODUCT_ARCHIVED")) {
        return MenuRuleViolation.productArchived();
      }
      if (message.contains("CATEGORY_ARCHIVED")) {
        return MenuRuleViolation.categoryArchived();
      }
      if (message.contains("MENU_ITEM_NOT_FOUND")) {
        return MenuFailure.itemNotFound();
      }
    }
    return exception;
  }

  /** Escapa curingas de LIKE. O termo sempre segue como parâmetro, nunca concatenado no SQL. */
  static String like(String value) {
    return "%" + value.toLowerCase(java.util.Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
        + "%";
  }
}
