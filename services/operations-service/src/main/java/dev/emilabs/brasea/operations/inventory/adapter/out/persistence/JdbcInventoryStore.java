package dev.emilabs.brasea.operations.inventory.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Direction;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventorySummary;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementRecord;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.NewMovement;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Page;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.StockItem;
import dev.emilabs.brasea.operations.inventory.application.port.InventoryPorts.InventoryStore;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Persistência do estoque. Lê ingredientes e categorias do mesmo banco (Operations mantém
 * catálogo, ingredientes e estoque no mesmo limite transacional) só para listar e validar; não
 * os altera. Toda consulta filtra organização e unidade; o RLS repete o filtro.
 */
@Repository
class JdbcInventoryStore implements InventoryStore {

  private static final String BALANCE_FROM = """
       from operations.ingredients i
       left join operations.ingredient_categories c
         on c.id = i.category_id and c.organization_id = i.organization_id
       left join operations.stock_balances b
         on b.organization_id = i.organization_id and b.ingredient_id = i.id and b.unit_id = :unit
      """;

  private static final String BALANCE_SELECT = """
      select i.id as ingredient_id, i.name, i.code, i.category_id, c.name as category_name, i.status,
             i.measurement_dimension, i.base_unit, coalesce(b.on_hand, 0) as on_hand,
             coalesce(b.reserved, 0) as reserved, b.last_movement_at
      """ + BALANCE_FROM;

  private static final String MOVEMENT_SELECT = """
      select m.id, m.organization_id, m.unit_id, m.ingredient_id, i.name as ingredient_name, i.measurement_dimension,
             m.movement_type, m.quantity, m.quantity_unit, m.delta, m.balance_after, m.reason, m.reverses_movement_id,
             r.id as reversed_by, m.actor_profile_id, m.created_at
        from operations.stock_movements m
        join operations.ingredients i on i.id = m.ingredient_id and i.organization_id = m.organization_id
        left join operations.stock_movements r
          on r.reverses_movement_id = m.id and r.organization_id = m.organization_id and r.unit_id = m.unit_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcInventoryStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Optional<StockItem> item(UUID organizationId, UUID ingredientId) {
    return jdbc.query("""
        select id, name, measurement_dimension, base_unit, status from operations.ingredients
         where organization_id = :org and id = :id
        """, new MapSqlParameterSource("org", organizationId).addValue("id", ingredientId), (rs, row) -> new StockItem(
            rs.getObject("id", UUID.class),
            rs.getString("name"),
            MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
            MeasurementUnit.valueOf(rs.getString("base_unit")),
            "ARCHIVED".equals(rs.getString("status")))).stream().findFirst();
  }

  @Override
  public BigDecimal lockBalance(UUID organizationId, UUID unitId, UUID ingredientId, Instant now) {
    MapSqlParameterSource params = scope(organizationId, unitId).addValue("ingredient", ingredientId)
        .addValue("now", Timestamp.from(now));
    try {
      jdbc.update("""
          insert into operations.stock_balances
            (organization_id, unit_id, ingredient_id, on_hand, reserved, last_movement_at, created_at, updated_at, version)
          values (:org, :unit, :ingredient, 0, 0, null, :now, :now, 0)
          on conflict do nothing
          """, params);
      return jdbc.queryForObject("""
          select on_hand from operations.stock_balances
           where organization_id = :org and unit_id = :unit and ingredient_id = :ingredient
             for update
          """, params, BigDecimal.class);
    } catch (DataAccessException exception) {
      throw InventorySqlErrors.translate(exception);
    }
  }

  @Override
  public void updateBalance(UUID organizationId, UUID unitId, UUID ingredientId, BigDecimal onHand, Instant now) {
    try {
      int updated = jdbc.update("""
          update operations.stock_balances
             set on_hand = :onHand, last_movement_at = :now, updated_at = greatest(updated_at, :now), version = version + 1
           where organization_id = :org and unit_id = :unit and ingredient_id = :ingredient
          """, scope(organizationId, unitId).addValue("ingredient", ingredientId).addValue("onHand", onHand)
              .addValue("now", Timestamp.from(now)));
      if (updated != 1) {
        throw new IllegalStateException("O saldo bloqueado não foi encontrado.");
      }
    } catch (DataAccessException exception) {
      throw InventorySqlErrors.translate(exception);
    }
  }

  @Override
  public void insertMovement(NewMovement movement) {
    try {
      jdbc.update("""
          insert into operations.stock_movements
            (id, organization_id, unit_id, ingredient_id, movement_type, quantity, quantity_unit, delta, balance_after,
             reason, reverses_movement_id, actor_profile_id, correlation_id, created_at)
          values (:id, :org, :unit, :ingredient, :type, :quantity, :quantityUnit, :delta, :balanceAfter,
             :reason, :reverses, :actor, :correlation, :created)
          """, scope(movement.organizationId(), movement.unitId())
              .addValue("id", movement.id())
              .addValue("ingredient", movement.ingredientId())
              .addValue("type", movement.type().name())
              .addValue("quantity", movement.quantity())
              .addValue("quantityUnit", movement.unit().name())
              .addValue("delta", movement.delta())
              .addValue("balanceAfter", movement.balanceAfter())
              .addValue("reason", movement.reason())
              .addValue("reverses", movement.reversesMovementId())
              .addValue("actor", movement.actorProfileId())
              .addValue("correlation", movement.correlationId())
              .addValue("created", Timestamp.from(movement.createdAt())));
    } catch (DataAccessException exception) {
      throw InventorySqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<MovementRecord> movementRecord(UUID organizationId, UUID unitId, UUID movementId) {
    return jdbc.query("""
        select id, ingredient_id, movement_type, delta from operations.stock_movements
         where organization_id = :org and unit_id = :unit and id = :id
        """, scope(organizationId, unitId).addValue("id", movementId), (rs, row) -> new MovementRecord(
            rs.getObject("id", UUID.class),
            rs.getObject("ingredient_id", UUID.class),
            MovementType.valueOf(rs.getString("movement_type")),
            rs.getBigDecimal("delta"))).stream().findFirst();
  }

  @Override
  public boolean reversed(UUID organizationId, UUID unitId, UUID movementId) {
    Boolean exists = jdbc.queryForObject("""
        select exists (select 1 from operations.stock_movements
                        where organization_id = :org and unit_id = :unit and reverses_movement_id = :id)
        """, scope(organizationId, unitId).addValue("id", movementId), Boolean.class);
    return Boolean.TRUE.equals(exists);
  }

  @Override
  public Optional<MovementView> movement(UUID organizationId, UUID unitId, UUID movementId) {
    return jdbc.query(MOVEMENT_SELECT + " where m.organization_id = :org and m.unit_id = :unit and m.id = :id",
        scope(organizationId, unitId).addValue("id", movementId), JdbcInventoryStore::movement).stream().findFirst();
  }

  @Override
  public Optional<BalanceView> balance(UUID organizationId, UUID unitId, UUID ingredientId) {
    return jdbc.query(BALANCE_SELECT + " where i.organization_id = :org and i.id = :id",
        scope(organizationId, unitId).addValue("id", ingredientId), (rs, row) -> balance(rs, unitId)).stream().findFirst();
  }

  @Override
  public Page<BalanceView> balances(UUID organizationId, UUID unitId, BalanceQuery query) {
    MapSqlParameterSource params = scope(organizationId, unitId);
    StringBuilder where = new StringBuilder(" where i.organization_id = :org");
    if (query.archived() != null) {
      where.append(" and i.status = :status");
      params.addValue("status", query.archived() ? "ARCHIVED" : "ACTIVE");
    }
    if (query.categoryId() != null) {
      where.append(" and i.category_id = :category");
      params.addValue("category", query.categoryId());
    }
    if (query.dimension() != null) {
      where.append(" and i.measurement_dimension = :dimension");
      params.addValue("dimension", query.dimension().name());
    }
    switch (query.stock()) {
      case IN_STOCK -> where.append(" and coalesce(b.on_hand, 0) > 0");
      case OUT_OF_STOCK -> where.append(" and coalesce(b.on_hand, 0) = 0");
      case ALL -> { }
    }
    if (query.search() != null) {
      where.append(" and (i.name_key like :search escape '\\' or lower(coalesce(i.code, '')) like :search escape '\\')");
      params.addValue("search", "%" + InventorySqlErrors.escapeLike(query.search().toLowerCase(Locale.ROOT)) + "%");
    }
    String direction = query.direction() == Direction.DESC ? "desc" : "asc";
    String order = switch (query.sort()) {
      case NAME -> " order by i.name_key " + direction + ", i.id asc";
      case ON_HAND -> " order by coalesce(b.on_hand, 0) " + direction + ", i.name_key asc, i.id asc";
      case LAST_MOVEMENT_AT -> " order by b.last_movement_at " + direction + " nulls last, i.name_key asc, i.id asc";
    };
    Long total = jdbc.queryForObject("select count(*)" + BALANCE_FROM + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<BalanceView> items = jdbc.query(BALANCE_SELECT + where + order + " limit :limit offset :offset", params,
        (rs, row) -> balance(rs, unitId));
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public Page<MovementView> movements(UUID organizationId, UUID unitId, MovementQuery query) {
    MapSqlParameterSource params = scope(organizationId, unitId);
    StringBuilder where = new StringBuilder(" where m.organization_id = :org and m.unit_id = :unit");
    if (query.ingredientId() != null) {
      where.append(" and m.ingredient_id = :ingredient");
      params.addValue("ingredient", query.ingredientId());
    }
    if (query.type() != null) {
      where.append(" and m.movement_type = :type");
      params.addValue("type", query.type().name());
    }
    if (query.from() != null) {
      where.append(" and m.created_at >= :from");
      params.addValue("from", Timestamp.from(query.from()));
    }
    if (query.to() != null) {
      where.append(" and m.created_at < :to");
      params.addValue("to", Timestamp.from(query.to()));
    }
    Long total = jdbc.queryForObject("select count(*) from operations.stock_movements m" + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<MovementView> items = jdbc.query(
        MOVEMENT_SELECT + where + " order by m.created_at desc, m.id desc limit :limit offset :offset", params,
        JdbcInventoryStore::movement);
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public InventorySummary summary(UUID organizationId, UUID unitId, Instant since) {
    return jdbc.queryForObject("""
        select count(*) filter (where i.status = 'ACTIVE') as active,
               count(*) filter (where i.status = 'ACTIVE' and coalesce(b.on_hand, 0) > 0) as in_stock,
               count(*) filter (where i.status = 'ACTIVE' and coalesce(b.on_hand, 0) = 0) as out_of_stock,
               (select count(*) from operations.stock_movements m
                 where m.organization_id = :org and m.unit_id = :unit and m.created_at >= :since) as movements,
               (select count(*) from operations.stock_movements m
                 where m.organization_id = :org and m.unit_id = :unit and m.created_at >= :since
                   and m.movement_type = 'LOSS') as losses
        """ + BALANCE_FROM + " where i.organization_id = :org",
        scope(organizationId, unitId).addValue("since", Timestamp.from(since)), (rs, row) -> new InventorySummary(
            rs.getLong("active"), rs.getLong("in_stock"), rs.getLong("out_of_stock"), rs.getLong("movements"),
            rs.getLong("losses")));
  }

  private static MapSqlParameterSource scope(UUID organizationId, UUID unitId) {
    return new MapSqlParameterSource("org", organizationId).addValue("unit", unitId);
  }

  private static BalanceView balance(ResultSet rs, UUID unitId) throws SQLException {
    Timestamp last = rs.getTimestamp("last_movement_at");
    return new BalanceView(
        rs.getObject("ingredient_id", UUID.class),
        unitId,
        rs.getString("name"),
        rs.getString("code"),
        rs.getObject("category_id", UUID.class),
        rs.getString("category_name"),
        "ARCHIVED".equals(rs.getString("status")),
        MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
        MeasurementUnit.valueOf(rs.getString("base_unit")),
        rs.getBigDecimal("on_hand"),
        rs.getBigDecimal("reserved"),
        last == null ? null : last.toInstant());
  }

  private static MovementView movement(ResultSet rs, int row) throws SQLException {
    return new MovementView(
        rs.getObject("id", UUID.class),
        rs.getObject("organization_id", UUID.class),
        rs.getObject("unit_id", UUID.class),
        rs.getObject("ingredient_id", UUID.class),
        rs.getString("ingredient_name"),
        MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
        MovementType.valueOf(rs.getString("movement_type")),
        rs.getBigDecimal("quantity"),
        MeasurementUnit.valueOf(rs.getString("quantity_unit")),
        rs.getBigDecimal("delta"),
        rs.getBigDecimal("balance_after"),
        rs.getString("reason"),
        rs.getObject("reverses_movement_id", UUID.class),
        rs.getObject("reversed_by", UUID.class),
        rs.getObject("actor_profile_id", UUID.class),
        rs.getTimestamp("created_at").toInstant());
  }
}
