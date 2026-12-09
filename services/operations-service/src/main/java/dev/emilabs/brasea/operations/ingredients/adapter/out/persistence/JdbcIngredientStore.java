package dev.emilabs.brasea.operations.ingredients.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Direction;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientSummary;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Page;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientCode;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientName;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.EnumMap;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Persistência de ingredientes com SQL parametrizado. Listagem com JOIN único (sem N+1),
 * ordenação por lista fechada e desempate estável por id. measurement_dimension não entra no
 * UPDATE: a role de runtime nem tem privilégio para alterá-la.
 */
@Repository
class JdbcIngredientStore implements IngredientStore {

  private static final String VIEW = """
      select i.id, i.organization_id, i.category_id, c.name as category_name, i.name, i.description, i.code,
             i.measurement_dimension, i.base_unit, i.status, i.created_at, i.updated_at, i.version
        from operations.ingredients i
        left join operations.ingredient_categories c
          on c.id = i.category_id and c.organization_id = i.organization_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcIngredientStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void insert(Ingredient ingredient) {
    try {
      jdbc.update("""
          insert into operations.ingredients
            (id, organization_id, category_id, name, name_key, description, code, measurement_dimension, base_unit,
             status, created_at, updated_at, version)
          values (:id, :org, :category, :name, :key, :description, :code, :dimension, :unit,
                  :status, :created, :updated, :version)
          """, params(ingredient)
          .addValue("dimension", ingredient.dimension().name())
          .addValue("created", Timestamp.from(ingredient.createdAt())));
    } catch (DataAccessException exception) {
      throw IngredientSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<Ingredient> find(UUID organizationId, UUID id) {
    return jdbc.query("""
        select id, organization_id, category_id, name, description, code, measurement_dimension, base_unit, status,
               created_at, updated_at, version
          from operations.ingredients where organization_id = :org and id = :id
        """, new MapSqlParameterSource("org", organizationId).addValue("id", id), (rs, row) -> Ingredient.restore(
            rs.getObject("id", UUID.class),
            rs.getObject("organization_id", UUID.class),
            rs.getObject("category_id", UUID.class),
            new IngredientName(rs.getString("name")),
            rs.getString("description"),
            IngredientCode.optional(rs.getString("code")),
            MeasurementDimension.parse(rs.getString("measurement_dimension")),
            MeasurementUnit.parse(rs.getString("base_unit")),
            IngredientStatus.parse(rs.getString("status"), IngredientRuleViolation::ingredient),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version"))).stream().findFirst();
  }

  @Override
  public boolean update(Ingredient ingredient, long expectedVersion) {
    try {
      return jdbc.update("""
          update operations.ingredients
             set category_id = :category, name = :name, name_key = :key, description = :description, code = :code,
                 base_unit = :unit, status = :status, updated_at = :updated, version = :version
           where organization_id = :org and id = :id and version = :expected
          """, params(ingredient).addValue("expected", expectedVersion)) == 1;
    } catch (DataAccessException exception) {
      throw IngredientSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<IngredientView> view(UUID organizationId, UUID id) {
    return jdbc.query(VIEW + " where i.organization_id = :org and i.id = :id",
        new MapSqlParameterSource("org", organizationId).addValue("id", id), JdbcIngredientStore::map).stream().findFirst();
  }

  @Override
  public Page<IngredientView> list(UUID organizationId, IngredientQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where i.organization_id = :org");
    if (query.status() != null) {
      where.append(" and i.status = :status");
      params.addValue("status", query.status().name());
    }
    if (query.categoryId() != null) {
      where.append(" and i.category_id = :category");
      params.addValue("category", query.categoryId());
    }
    if (query.dimension() != null) {
      where.append(" and i.measurement_dimension = :dimension");
      params.addValue("dimension", query.dimension().name());
    }
    if (query.baseUnit() != null) {
      where.append(" and i.base_unit = :unit");
      params.addValue("unit", query.baseUnit().name());
    }
    if (query.search() != null) {
      where.append(" and (i.name_key like :search escape '\\' or lower(coalesce(i.code, '')) like :search escape '\\')");
      params.addValue("search", "%" + IngredientSqlErrors.escapeLike(query.search().toLowerCase(Locale.ROOT)) + "%");
    }
    String direction = query.direction() == Direction.DESC ? "desc" : "asc";
    String order = switch (query.sort()) {
      case NAME -> " order by i.name_key " + direction + ", i.id asc";
      case CODE -> " order by i.code " + direction + " nulls last, i.id asc";
      case UPDATED_AT -> " order by i.updated_at " + direction + ", i.id asc";
      case CREATED_AT -> " order by i.created_at " + direction + ", i.id asc";
    };
    Long total = jdbc.queryForObject("select count(*) from operations.ingredients i" + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<IngredientView> items = jdbc.query(VIEW + where + order + " limit :limit offset :offset", params, JdbcIngredientStore::map);
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public IngredientSummary summary(UUID organizationId) {
    return jdbc.queryForObject("""
        select count(*) as total,
               count(*) filter (where status = 'ACTIVE') as active,
               count(*) filter (where status = 'ARCHIVED') as archived,
               count(*) filter (where status = 'ACTIVE' and measurement_dimension = 'MASS') as mass,
               count(*) filter (where status = 'ACTIVE' and measurement_dimension = 'VOLUME') as volume,
               count(*) filter (where status = 'ACTIVE' and measurement_dimension = 'COUNT') as count_units,
               (select count(*) from operations.ingredient_categories c
                 where c.organization_id = :org and c.status = 'ACTIVE') as categories
          from operations.ingredients where organization_id = :org
        """, new MapSqlParameterSource("org", organizationId), (rs, row) -> {
          var byDimension = new EnumMap<MeasurementDimension, Long>(MeasurementDimension.class);
          byDimension.put(MeasurementDimension.MASS, rs.getLong("mass"));
          byDimension.put(MeasurementDimension.VOLUME, rs.getLong("volume"));
          byDimension.put(MeasurementDimension.COUNT, rs.getLong("count_units"));
          return new IngredientSummary(
              rs.getLong("total"), rs.getLong("active"), rs.getLong("archived"), rs.getLong("categories"), byDimension);
        });
  }

  private static MapSqlParameterSource params(Ingredient ingredient) {
    return new MapSqlParameterSource("id", ingredient.id())
        .addValue("org", ingredient.organizationId())
        .addValue("category", ingredient.categoryId())
        .addValue("name", ingredient.name().value())
        .addValue("key", ingredient.name().key())
        .addValue("description", ingredient.description())
        .addValue("code", ingredient.code() == null ? null : ingredient.code().value())
        .addValue("unit", ingredient.baseUnit().name())
        .addValue("status", ingredient.status().name())
        .addValue("updated", Timestamp.from(ingredient.updatedAt()))
        .addValue("version", ingredient.version());
  }

  private static IngredientView map(ResultSet rs, int row) throws SQLException {
    return new IngredientView(
        rs.getObject("id", UUID.class),
        rs.getObject("organization_id", UUID.class),
        rs.getObject("category_id", UUID.class),
        rs.getString("category_name"),
        rs.getString("name"),
        rs.getString("description"),
        rs.getString("code"),
        MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
        MeasurementUnit.valueOf(rs.getString("base_unit")),
        IngredientStatus.valueOf(rs.getString("status")),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        rs.getLong("version"));
  }
}
