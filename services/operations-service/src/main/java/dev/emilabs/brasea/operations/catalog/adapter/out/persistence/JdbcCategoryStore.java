package dev.emilabs.brasea.operations.catalog.adapter.out.persistence;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Direction;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import dev.emilabs.brasea.operations.catalog.domain.category.CategoryName;
import dev.emilabs.brasea.operations.catalog.domain.category.ProductCategory;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcCategoryStore implements CategoryStore {

  private static final String VIEW = """
      select c.id, c.organization_id, c.name, c.description, c.status, c.created_at, c.updated_at, c.version,
             (select count(*) from operations.products p
               where p.organization_id = c.organization_id and p.category_id = c.id and p.status = 'ACTIVE') as active_products
        from operations.product_categories c
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcCategoryStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void insert(ProductCategory category) {
    try {
      jdbc.update("""
          insert into operations.product_categories
            (id, organization_id, name, name_key, description, status, created_at, updated_at, version)
          values (:id, :org, :name, :key, :description, :status, :created, :updated, :version)
          """, params(category).addValue("created", Timestamp.from(category.createdAt())));
    } catch (DataAccessException exception) {
      throw CatalogSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<ProductCategory> find(UUID organizationId, UUID id) {
    return jdbc.query("""
        select id, organization_id, name, description, status, created_at, updated_at, version
          from operations.product_categories where organization_id = :org and id = :id
        """, new MapSqlParameterSource("org", organizationId).addValue("id", id), (rs, row) -> ProductCategory.restore(
            rs.getObject("id", UUID.class),
            rs.getObject("organization_id", UUID.class),
            new CategoryName(rs.getString("name")),
            rs.getString("description"),
            CatalogStatus.parse(rs.getString("status"), CatalogRuleViolation::category),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version"))).stream().findFirst();
  }

  @Override
  public boolean update(ProductCategory category, long expectedVersion) {
    try {
      return jdbc.update("""
          update operations.product_categories
             set name = :name, name_key = :key, description = :description, status = :status,
                 updated_at = :updated, version = :version
           where organization_id = :org and id = :id and version = :expected
          """, params(category).addValue("expected", expectedVersion)) == 1;
    } catch (DataAccessException exception) {
      throw CatalogSqlErrors.translate(exception);
    }
  }

  @Override
  public long countActiveProducts(UUID organizationId, UUID categoryId) {
    Long count = jdbc.queryForObject("""
        select count(*) from operations.products
         where organization_id = :org and category_id = :id and status = 'ACTIVE'
        """, new MapSqlParameterSource("org", organizationId).addValue("id", categoryId), Long.class);
    return count == null ? 0 : count;
  }

  @Override
  public Optional<CategoryView> view(UUID organizationId, UUID id) {
    return jdbc.query(VIEW + " where c.organization_id = :org and c.id = :id",
        new MapSqlParameterSource("org", organizationId).addValue("id", id), JdbcCategoryStore::map).stream().findFirst();
  }

  @Override
  public Page<CategoryView> list(UUID organizationId, CategoryQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where c.organization_id = :org");
    if (query.status() != null) {
      where.append(" and c.status = :status");
      params.addValue("status", query.status().name());
    }
    if (query.search() != null) {
      where.append(" and c.name_key like :search escape '\\'");
      params.addValue("search", "%" + CatalogSearch.escapeLike(query.search().toLowerCase(java.util.Locale.ROOT)) + "%");
    }
    String direction = query.direction() == Direction.DESC ? "desc" : "asc";
    String order = switch (query.sort()) {
      case NAME -> " order by c.name_key " + direction + ", c.id asc";
      case UPDATED_AT -> " order by c.updated_at " + direction + ", c.id asc";
    };
    Long total = jdbc.queryForObject("select count(*) from operations.product_categories c" + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<CategoryView> items = jdbc.query(VIEW + where + order + " limit :limit offset :offset", params, JdbcCategoryStore::map);
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  private static MapSqlParameterSource params(ProductCategory category) {
    return new MapSqlParameterSource("id", category.id())
        .addValue("org", category.organizationId())
        .addValue("name", category.name().value())
        .addValue("key", category.name().key())
        .addValue("description", category.description())
        .addValue("status", category.status().name())
        .addValue("updated", Timestamp.from(category.updatedAt()))
        .addValue("version", category.version());
  }

  private static CategoryView map(ResultSet rs, int row) throws SQLException {
    return new CategoryView(
        rs.getObject("id", UUID.class),
        rs.getObject("organization_id", UUID.class),
        rs.getString("name"),
        rs.getString("description"),
        CatalogStatus.valueOf(rs.getString("status")),
        rs.getLong("active_products"),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        rs.getLong("version"));
  }
}
