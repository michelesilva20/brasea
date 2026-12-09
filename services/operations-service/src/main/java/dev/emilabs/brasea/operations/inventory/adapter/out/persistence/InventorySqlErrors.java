package dev.emilabs.brasea.operations.inventory.adapter.out.persistence;

import dev.emilabs.brasea.operations.inventory.domain.InventoryRuleViolation;
import java.sql.SQLException;
import org.springframework.dao.DataAccessException;

/**
 * Traduz as barreiras do PostgreSQL (CHECK, UNIQUE, overflow) para códigos de estoque. São a
 * segunda linha de defesa: o domínio recusa antes. Nunca devolve texto SQL ao cliente.
 */
final class InventorySqlErrors {

  private InventorySqlErrors() {}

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
    if ("23514".equals(state)
        && (message.contains("stock_balances_on_hand_check") || message.contains("stock_movements_balance_check"))) {
      return InventoryRuleViolation.insufficientStock();
    }
    if ("23505".equals(state) && message.contains("stock_movements_reversal_unique")) {
      return InventoryRuleViolation.alreadyReversed();
    }
    if ("22003".equals(state)) {
      return InventoryRuleViolation.quantity("A quantidade excede o limite permitido.");
    }
    return exception;
  }

  /** Escapa curingas de LIKE. O termo sempre segue como parâmetro, nunca concatenado no SQL. */
  static String escapeLike(String value) {
    return value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
