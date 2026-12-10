package dev.emilabs.brasea.operations.costing.adapter.out.persistence;

import dev.emilabs.brasea.operations.costing.application.CostFailure;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.domain.CostRuleViolation;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Locale;
import java.util.UUID;
import org.springframework.dao.DataAccessException;

/** SQL e mapeamentos compartilhados pelos adapters de custo. */
final class CostRows {

  /** Custo vigente (maior número) do ingrediente {@code i}. Nulo quando não há custo. */
  static final String CURRENT_COST_JOIN = """
       left join lateral (
         select x.ingredient_id as cost_ingredient_id, x.number, x.amount, x.quantity as cost_quantity,
                x.quantity_unit as cost_unit, x.canonical_quantity as cost_canonical, x.recorded_at, x.recorded_by
           from operations.ingredient_costs x
          where x.organization_id = i.organization_id and x.ingredient_id = i.id
          order by x.number desc limit 1) c on true
      """;

  static final String COST_COLUMNS =
      "c.cost_ingredient_id, c.number, c.amount, c.cost_quantity, c.cost_unit, c.cost_canonical, c.recorded_at, c.recorded_by";

  private CostRows() {}

  static CostEntry entry(ResultSet rs) throws SQLException {
    UUID ingredient = rs.getObject("cost_ingredient_id", UUID.class);
    if (ingredient == null) {
      return null;
    }
    return new CostEntry(ingredient, rs.getInt("number"),
        new ReferenceCost(rs.getBigDecimal("amount"), rs.getBigDecimal("cost_quantity"),
            MeasurementUnit.valueOf(rs.getString("cost_unit")), rs.getBigDecimal("cost_canonical")),
        rs.getTimestamp("recorded_at").toInstant(), rs.getObject("recorded_by", UUID.class));
  }

  /** Termo de LIKE com curingas escapados. Sempre segue como parâmetro, nunca no SQL. */
  static String like(String search) {
    return "%" + search.toLowerCase(Locale.ROOT).replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
  }

  /** Traduz constraint e gatilho para códigos de custo. Nunca devolve texto SQL ao cliente. */
  static RuntimeException translate(DataAccessException exception) {
    if (exception.getMostSpecificCause() instanceof SQLException sql) {
      String state = sql.getSQLState();
      String message = sql.getMessage() == null ? "" : sql.getMessage();
      if ("23505".equals(state) && message.contains("ingredient_costs_pkey")) {
        return CostFailure.costConflict();
      }
      if ("P0001".equals(state)) {
        if (message.contains("INGREDIENT_NOT_FOUND")) {
          return CostFailure.ingredientNotFound();
        }
        if (message.contains("INGREDIENT_ARCHIVED")) {
          return CostRuleViolation.ingredientArchived();
        }
        if (message.contains("INCOMPATIBLE_UNIT")) {
          return CostRuleViolation.incompatibleUnit();
        }
      }
    }
    return exception;
  }
}
