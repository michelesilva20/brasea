package dev.emilabs.brasea.operations.costing.adapter.out.persistence;

import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostSummary;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientRef;
import dev.emilabs.brasea.operations.costing.application.CostModels.Page;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.IngredientCostStore;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/** Livro de custos: só SELECT e INSERT. Ingredientes são lidos na mesma transação, sob RLS. */
@Repository
class JdbcIngredientCostStore implements IngredientCostStore {

  private static final String ENTRY = """
      select x.ingredient_id as cost_ingredient_id, x.number, x.amount, x.quantity as cost_quantity,
             x.quantity_unit as cost_unit, x.canonical_quantity as cost_canonical, x.recorded_at, x.recorded_by
        from operations.ingredient_costs x
       where x.organization_id = :org and x.ingredient_id = :ingredient
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcIngredientCostStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<IngredientRef> ingredient(UUID organizationId, UUID ingredientId) {
    return jdbc.query("""
        select id, measurement_dimension, status from operations.ingredients
         where organization_id = :org and id = :ingredient
        """, params(organizationId, ingredientId), (rs, row) -> new IngredientRef(rs.getObject("id", UUID.class),
            MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
            "ARCHIVED".equals(rs.getString("status")))).stream().findFirst();
  }

  @Override
  public CostEntry append(UUID organizationId, UUID ingredientId, ReferenceCost cost, Instant recordedAt, UUID recordedBy,
      String correlationId) {
    try {
      // Dois registros simultâneos disputam o mesmo número: o segundo recebe COST_CONFLICT.
      Integer number = jdbc.queryForObject("""
          insert into operations.ingredient_costs
            (organization_id, ingredient_id, number, amount, currency, quantity, quantity_unit, canonical_quantity,
             recorded_at, recorded_by, correlation_id)
          select :org, :ingredient, coalesce(max(number), 0) + 1, :amount, :currency, :quantity, :unit, :canonical,
                 :recorded, :by, :correlation
            from operations.ingredient_costs where organization_id = :org and ingredient_id = :ingredient
          returning number
          """, params(organizationId, ingredientId)
          .addValue("amount", cost.amount())
          .addValue("currency", ReferenceCost.CURRENCY)
          .addValue("quantity", cost.quantity())
          .addValue("unit", cost.unit().name())
          .addValue("canonical", cost.canonicalQuantity())
          .addValue("recorded", Timestamp.from(recordedAt))
          .addValue("by", recordedBy)
          .addValue("correlation",
              correlationId != null && correlationId.matches("[A-Za-z0-9-]{1,64}") ? correlationId : null,
              java.sql.Types.VARCHAR), Integer.class);
      return new CostEntry(ingredientId, number, cost, recordedAt, recordedBy);
    } catch (DataAccessException exception) {
      throw CostRows.translate(exception);
    }
  }

  @Override
  public Optional<CostEntry> entry(UUID organizationId, UUID ingredientId, int number) {
    return jdbc.query(ENTRY + " and x.number = :number", params(organizationId, ingredientId).addValue("number", number),
        (rs, row) -> CostRows.entry(rs)).stream().findFirst();
  }

  @Override
  public Page<CostEntry> entries(UUID organizationId, UUID ingredientId, int page, int size) {
    var params = params(organizationId, ingredientId);
    Long total = jdbc.queryForObject(
        "select count(*) from operations.ingredient_costs where organization_id = :org and ingredient_id = :ingredient",
        params, Long.class);
    List<CostEntry> items = jdbc.query(ENTRY + " order by x.number desc limit :limit offset :offset",
        params.addValue("limit", size).addValue("offset", (long) page * size), (rs, row) -> CostRows.entry(rs));
    return new Page<>(items, page, size, total == null ? 0 : total);
  }

  @Override
  public Page<IngredientCostView> list(UUID organizationId, IngredientCostQuery query) {
    var params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where i.organization_id = :org");
    if (query.archived() != null) {
      where.append(" and i.status = :status");
      params.addValue("status", query.archived() ? "ARCHIVED" : "ACTIVE");
    }
    if (query.withCost() != null) {
      where.append(query.withCost() ? " and c.number is not null" : " and c.number is null");
    }
    if (query.search() != null) {
      where.append(" and (i.name_key like :search escape '\\' or lower(coalesce(i.code, '')) like :search escape '\\')");
      params.addValue("search", CostRows.like(query.search()));
    }
    String direction = query.descending() ? " desc" : " asc";
    String order = switch (query.sort()) {
      case NAME -> " order by i.name_key" + direction + ", i.id";
      case RECORDED_AT -> " order by c.recorded_at" + direction + " nulls last, i.name_key, i.id";
    };
    String from = " from operations.ingredients i" + CostRows.CURRENT_COST_JOIN;
    Long total = jdbc.queryForObject("select count(*)" + from + where, params, Long.class);
    List<IngredientCostView> items = jdbc.query(
        "select i.id, i.name, i.code, i.status, i.measurement_dimension, i.base_unit, " + CostRows.COST_COLUMNS
            + from + where + order + " limit :limit offset :offset",
        params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size()),
        (rs, row) -> new IngredientCostView(
            rs.getObject("id", UUID.class),
            rs.getString("name"),
            rs.getString("code"),
            "ARCHIVED".equals(rs.getString("status")),
            MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
            MeasurementUnit.valueOf(rs.getString("base_unit")),
            CostRows.entry(rs)));
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public CostSummary summary(UUID organizationId) {
    return jdbc.queryForObject("""
        with active as (
          select i.id, exists (select 1 from operations.ingredient_costs c
                                where c.organization_id = i.organization_id and c.ingredient_id = i.id) as costed
            from operations.ingredients i where i.organization_id = :org and i.status = 'ACTIVE'),
        published as (
          select r.id, not exists (
                   select 1 from operations.recipe_version_items v
                    where v.organization_id = r.organization_id and v.recipe_id = r.id
                      and v.version_number = r.current_version
                      and not exists (select 1 from operations.ingredient_costs c
                                       where c.organization_id = v.organization_id
                                         and c.ingredient_id = v.ingredient_id)) as complete
            from operations.recipes r
           where r.organization_id = :org and r.status = 'ACTIVE' and r.current_version is not null)
        select (select count(*) from active) as active,
               (select count(*) from active where costed) as with_cost,
               (select count(*) from active where not costed) as without_cost,
               (select count(*) from published) as published,
               (select count(*) from published where complete) as complete,
               (select count(*) from published where not complete) as incomplete
        """, new MapSqlParameterSource("org", organizationId), (rs, row) -> new CostSummary(rs.getLong("active"),
            rs.getLong("with_cost"), rs.getLong("without_cost"), rs.getLong("published"), rs.getLong("complete"),
            rs.getLong("incomplete")));
  }

  private static MapSqlParameterSource params(UUID organizationId, UUID ingredientId) {
    return new MapSqlParameterSource("org", organizationId).addValue("ingredient", ingredientId);
  }
}
