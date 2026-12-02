package dev.emilabs.brasea.operations.catalog.adapter.out.persistence;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogSummary;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Direction;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import dev.emilabs.brasea.operations.catalog.domain.product.Product;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductName;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductSku;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
class JdbcProductStore implements ProductStore {

  /** Junção única com a categoria: a listagem não faz N+1. */
  private static final String VIEW = """
      select p.id, p.organization_id, p.category_id, c.name as category_name, p.name, p.description, p.sku,
             p.base_price_amount, p.base_price_currency, p.status, p.created_at, p.updated_at, p.version
        from operations.products p
        join operations.product_categories c
          on c.id = p.category_id and c.organization_id = p.organization_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcProductStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void insert(Product product) {
    try {
      jdbc.update("""
          insert into operations.products
            (id, organization_id, category_id, name, description, sku, base_price_amount, base_price_currency,
             status, created_at, updated_at, version)
          values (:id, :org, :category, :name, :description, :sku, :amount, :currency,
                  :status, :created, :updated, :version)
          """, params(product).addValue("created", Timestamp.from(product.createdAt())));
    } catch (DataAccessException exception) {
      throw CatalogSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<Product> find(UUID organizationId, UUID id) {
    return jdbc.query("""
        select id, organization_id, category_id, name, description, sku, base_price_amount, base_price_currency,
               status, created_at, updated_at, version
          from operations.products where organization_id = :org and id = :id
        """, new MapSqlParameterSource("org", organizationId).addValue("id", id), (rs, row) -> Product.restore(
            rs.getObject("id", UUID.class),
            rs.getObject("organization_id", UUID.class),
            rs.getObject("category_id", UUID.class),
            new ProductName(rs.getString("name")),
            rs.getString("description"),
            new ProductSku(rs.getString("sku")),
            new Money(rs.getBigDecimal("base_price_amount"), rs.getString("base_price_currency")),
            CatalogStatus.parse(rs.getString("status"), CatalogRuleViolation::product),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version"))).stream().findFirst();
  }

  @Override
  public boolean update(Product product, long expectedVersion) {
    try {
      return jdbc.update("""
          update operations.products
             set category_id = :category, name = :name, description = :description, sku = :sku,
                 base_price_amount = :amount, base_price_currency = :currency, status = :status,
                 updated_at = :updated, version = :version
           where organization_id = :org and id = :id and version = :expected
          """, params(product).addValue("expected", expectedVersion)) == 1;
    } catch (DataAccessException exception) {
      throw CatalogSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<ProductView> view(UUID organizationId, UUID id) {
    return jdbc.query(VIEW + " where p.organization_id = :org and p.id = :id",
        new MapSqlParameterSource("org", organizationId).addValue("id", id), JdbcProductStore::map).stream().findFirst();
  }

  @Override
  public Page<ProductView> list(UUID organizationId, ProductQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where p.organization_id = :org");
    if (query.status() != null) {
      where.append(" and p.status = :status");
      params.addValue("status", query.status().name());
    }
    if (query.categoryId() != null) {
      where.append(" and p.category_id = :category");
      params.addValue("category", query.categoryId());
    }
    if (query.search() != null) {
      where.append(" and (lower(p.name) like :name escape '\\' or p.sku like :sku escape '\\')");
      params.addValue("name", "%" + CatalogSearch.escapeLike(query.search().toLowerCase(Locale.ROOT)) + "%");
      params.addValue("sku", "%" + CatalogSearch.escapeLike(query.search().toUpperCase(Locale.ROOT)) + "%");
    }
    String direction = query.direction() == Direction.DESC ? "desc" : "asc";
    // Lista fechada de colunas: o parâmetro sort nunca chega ao SQL como texto livre.
    String column = switch (query.sort()) {
      case NAME -> "lower(p.name)";
      case SKU -> "p.sku";
      case BASE_PRICE -> "p.base_price_amount";
      case UPDATED_AT -> "p.updated_at";
      case CREATED_AT -> "p.created_at";
    };
    Long total = jdbc.queryForObject("select count(*) from operations.products p" + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<ProductView> items = jdbc.query(
        VIEW + where + " order by " + column + " " + direction + ", p.id asc limit :limit offset :offset",
        params, JdbcProductStore::map);
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public CatalogSummary summary(UUID organizationId) {
    return jdbc.queryForObject("""
        select (select count(*) from operations.products where organization_id = :org) as total,
               (select count(*) from operations.products where organization_id = :org and status = 'ACTIVE') as active,
               (select count(*) from operations.products where organization_id = :org and status = 'ARCHIVED') as archived,
               (select count(*) from operations.product_categories where organization_id = :org and status = 'ACTIVE') as categories
        """, new MapSqlParameterSource("org", organizationId), (rs, row) -> new CatalogSummary(
            rs.getLong("total"), rs.getLong("active"), rs.getLong("archived"), rs.getLong("categories")));
  }

  private static MapSqlParameterSource params(Product product) {
    return new MapSqlParameterSource("id", product.id())
        .addValue("org", product.organizationId())
        .addValue("category", product.categoryId())
        .addValue("name", product.name().value())
        .addValue("description", product.description())
        .addValue("sku", product.sku().value())
        .addValue("amount", product.basePrice().amount())
        .addValue("currency", product.basePrice().currency())
        .addValue("status", product.status().name())
        .addValue("updated", Timestamp.from(product.updatedAt()))
        .addValue("version", product.version());
  }

  private static ProductView map(ResultSet rs, int row) throws SQLException {
    return new ProductView(
        rs.getObject("id", UUID.class),
        rs.getObject("organization_id", UUID.class),
        rs.getObject("category_id", UUID.class),
        rs.getString("category_name"),
        rs.getString("name"),
        rs.getString("description"),
        rs.getString("sku"),
        rs.getBigDecimal("base_price_amount").setScale(2).toPlainString(),
        rs.getString("base_price_currency"),
        CatalogStatus.valueOf(rs.getString("status")),
        rs.getTimestamp("created_at").toInstant(),
        rs.getTimestamp("updated_at").toInstant(),
        rs.getLong("version"));
  }
}
