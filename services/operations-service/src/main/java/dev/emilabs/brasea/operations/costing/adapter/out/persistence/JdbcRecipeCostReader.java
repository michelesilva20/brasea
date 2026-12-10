package dev.emilabs.brasea.operations.costing.adapter.out.persistence;

import dev.emilabs.brasea.operations.costing.application.CostModels.Page;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeContentKind;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeHead;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeItem;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.RecipeCostReader;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leitura de fichas, itens e preço do produto no mesmo banco e transação (padrão de Recipes e
 * Inventory). Só SELECT: Costing nunca grava em Recipes, Ingredients ou Catalog.
 */
@Repository
class JdbcRecipeCostReader implements RecipeCostReader {

  private static final String PUBLISHED_HEAD = """
      select r.id, r.name, r.status, r.name_key, v.number as version_number, r.product_id, p.name as product_name,
             p.base_price_amount, v.yield_quantity, v.yield_unit
      """;
  private static final String PUBLISHED_FROM = """
       from operations.recipes r
       join operations.recipe_versions v
         on v.organization_id = r.organization_id and v.recipe_id = r.id and v.number = r.current_version
       left join operations.products p on p.id = r.product_id and p.organization_id = r.organization_id
      """;
  private static final String DRAFT = """
      select r.id, r.name, r.status, cast(null as integer) as version_number, r.product_id, p.name as product_name,
             p.base_price_amount, r.draft_yield_quantity as yield_quantity, r.draft_yield_unit as yield_unit
        from operations.recipes r
        left join operations.products p on p.id = r.product_id and p.organization_id = r.organization_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcRecipeCostReader(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public boolean exists(UUID organizationId, UUID recipeId) {
    return Boolean.TRUE.equals(jdbc.queryForObject(
        "select exists (select 1 from operations.recipes where organization_id = :org and id = :recipe)",
        new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId), Boolean.class));
  }

  @Override
  public Page<RecipeHead> published(UUID organizationId, RecipeCostQuery query) {
    var params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where r.organization_id = :org and r.status = 'ACTIVE'");
    if (query.search() != null) {
      where.append(" and (r.name_key like :search escape '\\' or lower(coalesce(p.name, '')) like :search escape '\\')");
      params.addValue("search", CostRows.like(query.search()));
    }
    if (query.complete() != null) {
      where.append(query.complete() ? " and not exists (" : " and exists (").append("""
          select 1 from operations.recipe_version_items x
           where x.organization_id = r.organization_id and x.recipe_id = r.id and x.version_number = v.number
             and not exists (select 1 from operations.ingredient_costs c
                              where c.organization_id = x.organization_id and c.ingredient_id = x.ingredient_id))
          """);
    }
    Long total = jdbc.queryForObject("select count(*)" + PUBLISHED_FROM + where, params, Long.class);
    List<RecipeHead> items = jdbc.query(
        PUBLISHED_HEAD + PUBLISHED_FROM + where + " order by r.name_key " + (query.descending() ? "desc" : "asc")
            + ", r.id limit :limit offset :offset",
        params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size()),
        (rs, row) -> headOf(rs));
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public Optional<RecipeHead> head(UUID organizationId, UUID recipeId, RecipeContentKind content) {
    String sql = content == RecipeContentKind.PUBLISHED ? PUBLISHED_HEAD + PUBLISHED_FROM : DRAFT;
    return jdbc.query(sql + " where r.organization_id = :org and r.id = :recipe",
        new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId), (rs, row) -> headOf(rs))
        .stream().findFirst();
  }

  @Override
  public Map<UUID, List<RecipeItem>> items(UUID organizationId, Collection<UUID> recipeIds, RecipeContentKind content) {
    Map<UUID, List<RecipeItem>> found = new HashMap<>();
    if (recipeIds.isEmpty()) {
      return found;
    }
    String from = content == RecipeContentKind.PUBLISHED
        ? """
           from operations.recipe_version_items t
           join operations.recipes r
             on r.organization_id = t.organization_id and r.id = t.recipe_id and r.current_version = t.version_number
          """
        : " from operations.recipe_draft_items t ";
    jdbc.query("""
        select t.recipe_id, t.ingredient_id, i.name as ingredient_name, i.status as ingredient_status,
               t.quantity, t.quantity_unit, t.canonical_quantity,
        """ + " " + CostRows.COST_COLUMNS + from
            + " join operations.ingredients i on i.id = t.ingredient_id and i.organization_id = t.organization_id"
            + CostRows.CURRENT_COST_JOIN
            + " where t.organization_id = :org and t.recipe_id in (:recipes) order by t.recipe_id, t.position",
        new MapSqlParameterSource("org", organizationId).addValue("recipes", recipeIds), rs -> {
          found.computeIfAbsent(rs.getObject("recipe_id", UUID.class), id -> new ArrayList<>()).add(new RecipeItem(
              rs.getObject("ingredient_id", UUID.class),
              rs.getString("ingredient_name"),
              "ARCHIVED".equals(rs.getString("ingredient_status")),
              rs.getBigDecimal("quantity"),
              MeasurementUnit.valueOf(rs.getString("quantity_unit")),
              rs.getBigDecimal("canonical_quantity"),
              CostRows.entry(rs)));
        });
    return found;
  }

  private static RecipeHead headOf(ResultSet rs) throws SQLException {
    return new RecipeHead(
        rs.getObject("id", UUID.class),
        rs.getString("name"),
        "ARCHIVED".equals(rs.getString("status")),
        (Integer) rs.getObject("version_number"),
        rs.getObject("product_id", UUID.class),
        rs.getString("product_name"),
        rs.getBigDecimal("base_price_amount"),
        rs.getBigDecimal("yield_quantity"),
        rs.getString("yield_unit"));
  }
}
