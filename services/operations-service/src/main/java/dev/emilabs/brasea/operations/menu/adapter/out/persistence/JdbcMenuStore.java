package dev.emilabs.brasea.operations.menu.adapter.out.persistence;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Candidate;
import dev.emilabs.brasea.operations.menu.application.MenuModels.LockedItem;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuQuery;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuSummary;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Placement;
import dev.emilabs.brasea.operations.menu.application.MenuModels.ProductRef;
import dev.emilabs.brasea.operations.menu.application.port.MenuPorts.MenuStore;
import dev.emilabs.brasea.operations.menu.domain.Availability;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import dev.emilabs.brasea.operations.menu.domain.MenuPrice;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.dao.DataAccessException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Cardápio no mesmo banco e transação do catálogo. Produto, categoria e ficha técnica são só
 * lidos (SELECT); o preço efetivo e a visibilidade (produto e categoria ativos, item não
 * removido) são decididos na leitura, então arquivar e restaurar no catálogo não apaga a
 * configuração da unidade (P9).
 */
@Repository
class JdbcMenuStore implements MenuStore {

  /** Ficha técnica ativa e publicada do produto: sem ela, o item leva o selo "sem ficha técnica". */
  private static final String HAS_RECIPE = """
      exists (select 1 from operations.recipes r
               where r.organization_id = p.organization_id and r.product_id = p.id
                 and r.status = 'ACTIVE' and r.current_version is not null)
      """;

  private static final String ITEM_SELECT = """
      select mi.id, mi.unit_id, mi.product_id, p.name as product_name, p.sku, p.category_id, c.name as category_name,
             s.position as section_position, mi.position, mi.unit_price_amount, mi.unit_price_currency,
             p.base_price_amount, p.base_price_currency, mi.availability, mi.pause_reason, mi.version, mi.updated_at,
      """ + HAS_RECIPE + """
       as has_recipe
        from operations.menu_items mi
        join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
        join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
        left join operations.menu_sections s
          on s.organization_id = mi.organization_id and s.unit_id = mi.unit_id and s.category_id = p.category_id
       where mi.organization_id = :org and mi.unit_id = :unit
         and not mi.removed and p.status = 'ACTIVE' and c.status = 'ACTIVE'
      """;

  private static final String ITEM_ORDER = """
       order by s.position nulls last, c.name_key, c.id, mi.position, lower(p.name), mi.id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcMenuStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public long version(UUID organizationId, UUID unitId) {
    return jdbc.query("select version from operations.menus where organization_id = :org and unit_id = :unit",
        scope(organizationId, unitId), (rs, row) -> rs.getLong("version")).stream().findFirst().orElse(0L);
  }

  @Override
  public long lockMenu(UUID organizationId, UUID unitId, Instant now) {
    var params = scope(organizationId, unitId).addValue("now", Timestamp.from(now));
    jdbc.update("""
        insert into operations.menus (organization_id, unit_id, version, created_at, updated_at)
        values (:org, :unit, 0, :now, :now)
        on conflict do nothing
        """, params);
    Long version = jdbc.queryForObject(
        "select version from operations.menus where organization_id = :org and unit_id = :unit for update",
        params, Long.class);
    return version == null ? 0 : version;
  }

  @Override
  public void bumpMenu(UUID organizationId, UUID unitId, long version, Instant now) {
    jdbc.update("""
        update operations.menus set version = :version, updated_at = :now
         where organization_id = :org and unit_id = :unit
        """, scope(organizationId, unitId).addValue("version", version).addValue("now", Timestamp.from(now)));
  }

  @Override
  public List<MenuItemView> items(UUID organizationId, UUID unitId, MenuQuery query) {
    var params = scope(organizationId, unitId);
    StringBuilder where = new StringBuilder();
    if (query.search() != null) {
      where.append(" and (lower(p.name) like :search escape '\\' or lower(p.sku) like :search escape '\\')");
      params.addValue("search", MenuSqlErrors.like(query.search()));
    }
    if (query.sectionId() != null) {
      where.append(" and p.category_id = :section");
      params.addValue("section", query.sectionId());
    }
    if (query.availability() != null) {
      where.append(" and mi.availability = :availability");
      params.addValue("availability", query.availability().name());
    }
    return jdbc.query(ITEM_SELECT + where + ITEM_ORDER, params, (rs, row) -> view(rs));
  }

  @Override
  public Optional<MenuItemView> item(UUID organizationId, UUID unitId, UUID itemId) {
    return jdbc.query(ITEM_SELECT + " and mi.id = :item", scope(organizationId, unitId).addValue("item", itemId),
        (rs, row) -> view(rs)).stream().findFirst();
  }

  @Override
  public List<MenuItemView> itemsOfProducts(UUID organizationId, UUID unitId, Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return List.of();
    }
    return jdbc.query(ITEM_SELECT + " and mi.product_id in (:products)" + ITEM_ORDER,
        scope(organizationId, unitId).addValue("products", productIds), (rs, row) -> view(rs));
  }

  @Override
  public Map<UUID, ProductRef> products(UUID organizationId, Collection<UUID> productIds) {
    Map<UUID, ProductRef> found = new HashMap<>();
    if (productIds.isEmpty()) {
      return found;
    }
    jdbc.query("""
        select p.id, p.category_id, p.status, c.status as category_status
          from operations.products p
          join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
         where p.organization_id = :org and p.id in (:products)
        """, new MapSqlParameterSource("org", organizationId).addValue("products", productIds), rs -> {
          UUID id = rs.getObject("id", UUID.class);
          found.put(id, new ProductRef(id, rs.getObject("category_id", UUID.class),
              !"ACTIVE".equals(rs.getString("status")), !"ACTIVE".equals(rs.getString("category_status"))));
        });
    return found;
  }

  @Override
  public Set<UUID> productsOnMenu(UUID organizationId, UUID unitId, Collection<UUID> productIds) {
    if (productIds.isEmpty()) {
      return Set.of();
    }
    return new HashSet<>(jdbc.queryForList("""
        select product_id from operations.menu_items
         where organization_id = :org and unit_id = :unit and not removed and product_id in (:products)
        """, scope(organizationId, unitId).addValue("products", productIds), UUID.class));
  }

  @Override
  public void ensureSection(UUID organizationId, UUID unitId, UUID categoryId, Instant now) {
    jdbc.update("""
        insert into operations.menu_sections (organization_id, unit_id, category_id, position, created_at, updated_at)
        select :org, :unit, :category,
               coalesce((select max(position) + 1 from operations.menu_sections
                          where organization_id = :org and unit_id = :unit), 0),
               :now, :now
        on conflict do nothing
        """, scope(organizationId, unitId).addValue("category", categoryId).addValue("now", Timestamp.from(now)));
  }

  @Override
  public int nextPosition(UUID organizationId, UUID unitId, UUID categoryId) {
    Integer next = jdbc.queryForObject("""
        select coalesce(max(mi.position) + 1, 0)
          from operations.menu_items mi
          join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
         where mi.organization_id = :org and mi.unit_id = :unit and not mi.removed and p.category_id = :category
        """, scope(organizationId, unitId).addValue("category", categoryId), Integer.class);
    return next == null ? 0 : next;
  }

  @Override
  public void insert(UUID organizationId, UUID unitId, MenuItem item, int position, Instant now) {
    try {
      jdbc.update("""
          insert into operations.menu_items
            (id, organization_id, unit_id, product_id, position, unit_price_amount, unit_price_currency, availability,
             pause_reason, removed, removed_at, created_at, updated_at, version)
          values (:id, :org, :unit, :product, :position, :amount, :currency, :availability, :reason, false, null,
                  :now, :now, :version)
          """, itemParams(organizationId, unitId, item, now).addValue("product", item.productId())
          .addValue("position", position));
    } catch (DataAccessException exception) {
      throw MenuSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<LockedItem> lock(UUID organizationId, UUID unitId, UUID itemId) {
    return jdbc.query("""
        select mi.id, mi.product_id, mi.unit_price_amount, mi.unit_price_currency, mi.availability, mi.pause_reason,
               mi.version, mi.removed, p.status as product_status, c.status as category_status
          from operations.menu_items mi
          join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
          join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
         where mi.organization_id = :org and mi.unit_id = :unit and mi.id = :item
           for update of mi
        """, scope(organizationId, unitId).addValue("item", itemId), (rs, row) -> new LockedItem(
            new MenuItem(rs.getObject("id", UUID.class), rs.getObject("product_id", UUID.class),
                MenuPrice.stored(rs.getBigDecimal("unit_price_amount"), rs.getString("unit_price_currency")),
                Availability.valueOf(rs.getString("availability")), rs.getString("pause_reason"),
                rs.getLong("version")),
            !rs.getBoolean("removed") && "ACTIVE".equals(rs.getString("product_status"))
                && "ACTIVE".equals(rs.getString("category_status"))))
        .stream().findFirst();
  }

  @Override
  public void update(UUID organizationId, UUID unitId, MenuItem item, Instant now) {
    try {
      jdbc.update("""
          update operations.menu_items
             set unit_price_amount = :amount, unit_price_currency = :currency, availability = :availability,
                 pause_reason = :reason, updated_at = :now, version = :version
           where organization_id = :org and unit_id = :unit and id = :id
          """, itemParams(organizationId, unitId, item, now));
    } catch (DataAccessException exception) {
      throw MenuSqlErrors.translate(exception);
    }
  }

  @Override
  public void remove(UUID organizationId, UUID unitId, UUID itemId, long version, Instant now) {
    jdbc.update("""
        update operations.menu_items
           set removed = true, removed_at = :now, updated_at = :now, version = :version
         where organization_id = :org and unit_id = :unit and id = :item
        """, scope(organizationId, unitId).addValue("item", itemId).addValue("version", version)
        .addValue("now", Timestamp.from(now)));
  }

  @Override
  public void reorder(
      UUID organizationId, UUID unitId, Map<UUID, Integer> sections, Map<UUID, Integer> items, Instant now) {
    Timestamp at = Timestamp.from(now);
    for (var section : sections.entrySet()) {
      jdbc.update("""
          insert into operations.menu_sections (organization_id, unit_id, category_id, position, created_at, updated_at)
          values (:org, :unit, :category, :position, :now, :now)
          on conflict (organization_id, unit_id, category_id)
          do update set position = excluded.position, updated_at = excluded.updated_at
          """, scope(organizationId, unitId).addValue("category", section.getKey())
          .addValue("position", section.getValue()).addValue("now", at));
    }
    for (var item : items.entrySet()) {
      jdbc.update("""
          update operations.menu_items set position = :position, updated_at = :now
           where organization_id = :org and unit_id = :unit and id = :item and not removed
          """, scope(organizationId, unitId).addValue("item", item.getKey()).addValue("position", item.getValue())
          .addValue("now", at));
    }
  }

  @Override
  public MenuSummary summary(UUID organizationId, UUID unitId) {
    return jdbc.queryForObject("""
        with visible as (
          select mi.availability, mi.unit_price_amount,
        """ + HAS_RECIPE + """
         as has_recipe
            from operations.menu_items mi
            join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
            join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
           where mi.organization_id = :org and mi.unit_id = :unit
             and not mi.removed and p.status = 'ACTIVE' and c.status = 'ACTIVE')
        select (select count(*) from visible) as items,
               (select count(*) from visible where availability = 'PAUSED') as paused,
               (select count(*) from visible where unit_price_amount is not null) as with_unit_price,
               (select count(*) from visible where not has_recipe) as without_recipe,
               (select count(*)
                  from operations.products p
                  join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
                 where p.organization_id = :org and p.status = 'ACTIVE' and c.status = 'ACTIVE'
                   and not exists (select 1 from operations.menu_items mi
                                    where mi.organization_id = p.organization_id and mi.unit_id = :unit
                                      and mi.product_id = p.id and not mi.removed)) as off_menu
        """, scope(organizationId, unitId), (rs, row) -> new MenuSummary(rs.getLong("items"), rs.getLong("paused"),
            rs.getLong("with_unit_price"), rs.getLong("off_menu"), rs.getLong("without_recipe")));
  }

  @Override
  public List<Candidate> candidates(UUID organizationId, UUID unitId, String search, int limit) {
    var params = scope(organizationId, unitId).addValue("limit", limit);
    String filter = "";
    if (search != null) {
      filter = " and (lower(p.name) like :search escape '\\' or lower(p.sku) like :search escape '\\')";
      params.addValue("search", MenuSqlErrors.like(search));
    }
    return jdbc.query("""
        select p.id, p.name, p.sku, p.category_id, c.name as category_name, p.base_price_amount, p.base_price_currency,
        """ + HAS_RECIPE + """
         as has_recipe
          from operations.products p
          join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
         where p.organization_id = :org and p.status = 'ACTIVE' and c.status = 'ACTIVE'
           and not exists (select 1 from operations.menu_items mi
                            where mi.organization_id = p.organization_id and mi.unit_id = :unit
                              and mi.product_id = p.id and not mi.removed)
        """ + filter + " order by lower(p.name), p.id limit :limit", params, (rs, row) -> new Candidate(
            rs.getObject("id", UUID.class), rs.getString("name"), rs.getString("sku"),
            rs.getObject("category_id", UUID.class), rs.getString("category_name"),
            MenuPrice.stored(rs.getBigDecimal("base_price_amount"), rs.getString("base_price_currency")),
            rs.getBoolean("has_recipe")));
  }

  @Override
  public List<Placement> placements(UUID organizationId, UUID unitId, UUID productId) {
    var params = new MapSqlParameterSource("org", organizationId).addValue("product", productId);
    String unitFilter = "";
    if (unitId != null) {
      unitFilter = " and mi.unit_id = :unit";
      params.addValue("unit", unitId);
    }
    return jdbc.query("""
        select mi.unit_id, mi.id, mi.unit_price_amount, mi.unit_price_currency, mi.availability,
               p.base_price_amount, p.base_price_currency
          from operations.menu_items mi
          join operations.products p on p.id = mi.product_id and p.organization_id = mi.organization_id
          join operations.product_categories c on c.id = p.category_id and c.organization_id = p.organization_id
         where mi.organization_id = :org and mi.product_id = :product
           and not mi.removed and p.status = 'ACTIVE' and c.status = 'ACTIVE'
        """ + unitFilter + " order by mi.unit_id", params, (rs, row) -> new Placement(
            rs.getObject("unit_id", UUID.class), rs.getObject("id", UUID.class),
            MenuPrice.stored(rs.getBigDecimal("unit_price_amount"), rs.getString("unit_price_currency")),
            MenuPrice.stored(rs.getBigDecimal("base_price_amount"), rs.getString("base_price_currency")),
            Availability.valueOf(rs.getString("availability"))));
  }

  private static MenuItemView view(ResultSet rs) throws SQLException {
    return new MenuItemView(
        rs.getObject("id", UUID.class),
        rs.getObject("unit_id", UUID.class),
        rs.getObject("product_id", UUID.class),
        rs.getString("product_name"),
        rs.getString("sku"),
        rs.getObject("category_id", UUID.class),
        rs.getString("category_name"),
        (Integer) rs.getObject("section_position"),
        rs.getInt("position"),
        MenuPrice.stored(rs.getBigDecimal("unit_price_amount"), rs.getString("unit_price_currency")),
        MenuPrice.stored(rs.getBigDecimal("base_price_amount"), rs.getString("base_price_currency")),
        Availability.valueOf(rs.getString("availability")),
        rs.getString("pause_reason"),
        rs.getBoolean("has_recipe"),
        rs.getLong("version"),
        rs.getTimestamp("updated_at").toInstant());
  }

  private static MapSqlParameterSource scope(UUID organizationId, UUID unitId) {
    return new MapSqlParameterSource("org", organizationId).addValue("unit", unitId);
  }

  private static MapSqlParameterSource itemParams(UUID organizationId, UUID unitId, MenuItem item, Instant now) {
    Money price = item.unitPrice();
    return scope(organizationId, unitId)
        .addValue("id", item.id())
        .addValue("amount", price == null ? null : price.amount())
        .addValue("currency", price == null ? null : price.currency())
        .addValue("availability", item.availability().name())
        .addValue("reason", item.pauseReason())
        .addValue("version", item.version())
        .addValue("now", Timestamp.from(now));
  }
}
