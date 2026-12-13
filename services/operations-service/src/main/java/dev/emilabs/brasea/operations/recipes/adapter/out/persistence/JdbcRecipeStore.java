package dev.emilabs.brasea.operations.recipes.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ContentView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Direction;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ItemView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Page;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeQuery;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeSummary;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionView;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeStore;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent;
import dev.emilabs.brasea.operations.recipes.domain.RecipeStatus;
import dev.emilabs.brasea.operations.recipes.domain.RecipeYield;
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
 * Persistência de fichas técnicas com SQL parametrizado. O rascunho é substituído por inteiro
 * (DELETE + INSERT nas tabelas do rascunho). Versões publicadas só recebem INSERT: a role de
 * runtime nem tem privilégio de UPDATE ou DELETE nelas. Ingredientes e produtos são lidos na
 * mesma transação, filtrados pela organização (o RLS repete o filtro).
 */
@Repository
class JdbcRecipeStore implements RecipeStore {

  private static final String HEADER = """
      select r.id, r.organization_id, r.name, r.description, r.product_id, r.status, r.current_version, r.published_at,
             r.draft_dirty, r.draft_yield_quantity, r.draft_yield_unit, r.draft_notes, r.created_at, r.updated_at,
             r.version, p.name as product_name, p.status as product_status
        from operations.recipes r
        left join operations.products p on p.id = r.product_id and p.organization_id = r.organization_id
      """;

  private final NamedParameterJdbcTemplate jdbc;

  JdbcRecipeStore(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public void insert(Recipe recipe) {
    try {
      jdbc.update("""
          insert into operations.recipes
            (id, organization_id, name, name_key, description, product_id, status, current_version, published_at,
             draft_dirty, created_at, updated_at, version)
          values (:id, :org, :name, :key, :description, :product, :status, :current, :published,
                  :dirty, :created, :updated, :version)
          """, params(recipe).addValue("created", Timestamp.from(recipe.createdAt())));
    } catch (DataAccessException exception) {
      throw RecipeSqlErrors.translate(exception);
    }
  }

  @Override
  public Optional<Recipe> find(UUID organizationId, UUID id) {
    return findRecipe(organizationId, id, "");
  }

  @Override
  public Optional<Recipe> lock(UUID organizationId, UUID id) {
    return findRecipe(organizationId, id, " for update");
  }

  private Optional<Recipe> findRecipe(UUID organizationId, UUID id, String suffix) {
    return jdbc.query("""
        select id, organization_id, name, description, product_id, status, current_version, published_at, draft_dirty,
               created_at, updated_at, version
          from operations.recipes where organization_id = :org and id = :id
        """ + suffix, new MapSqlParameterSource("org", organizationId).addValue("id", id), (rs, row) -> Recipe.restore(
            rs.getObject("id", UUID.class),
            rs.getObject("organization_id", UUID.class),
            rs.getString("name"),
            rs.getString("description"),
            rs.getObject("product_id", UUID.class),
            RecipeStatus.valueOf(rs.getString("status")),
            (Integer) rs.getObject("current_version"),
            instant(rs, "published_at"),
            rs.getBoolean("draft_dirty"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version"))).stream().findFirst();
  }

  @Override
  public boolean update(Recipe recipe, long expectedVersion) {
    try {
      return jdbc.update("""
          update operations.recipes
             set name = :name, name_key = :key, description = :description, product_id = :product, status = :status,
                 current_version = :current, published_at = :published, draft_dirty = :dirty, updated_at = :updated,
                 version = :version
           where organization_id = :org and id = :id and version = :expected
          """, params(recipe).addValue("expected", expectedVersion)) == 1;
    } catch (DataAccessException exception) {
      throw RecipeSqlErrors.translate(exception);
    }
  }

  @Override
  public RecipeContent draft(UUID organizationId, UUID recipeId) {
    var params = new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId);
    var head = jdbc.queryForMap("""
        select draft_yield_quantity, draft_yield_unit, draft_notes from operations.recipes
         where organization_id = :org and id = :recipe
        """, params);
    RecipeYield yield = head.get("draft_yield_quantity") == null ? null
        : new RecipeYield((BigDecimal) head.get("draft_yield_quantity"), RecipeYield.Unit.valueOf((String) head.get("draft_yield_unit")));
    List<RecipeContent.Item> items = jdbc.query("""
        select ingredient_id, quantity, quantity_unit, canonical_quantity from operations.recipe_draft_items
         where organization_id = :org and recipe_id = :recipe order by position
        """, params, (rs, row) -> new RecipeContent.Item(rs.getObject("ingredient_id", UUID.class),
            rs.getBigDecimal("quantity"), MeasurementUnit.valueOf(rs.getString("quantity_unit")),
            rs.getBigDecimal("canonical_quantity")));
    List<String> steps = jdbc.queryForList("""
        select instruction from operations.recipe_draft_steps
         where organization_id = :org and recipe_id = :recipe order by position
        """, params, String.class);
    return new RecipeContent(yield, items, steps, (String) head.get("draft_notes"));
  }

  @Override
  public void replaceDraft(UUID organizationId, UUID recipeId, RecipeContent draft) {
    var params = new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId);
    try {
      jdbc.update("""
          update operations.recipes set draft_yield_quantity = :quantity, draft_yield_unit = :unit, draft_notes = :notes
           where organization_id = :org and id = :recipe
          """, new MapSqlParameterSource(params.getValues())
          .addValue("quantity", draft.yield() == null ? null : draft.yield().quantity())
          .addValue("unit", draft.yield() == null ? null : draft.yield().unit().name())
          .addValue("notes", draft.notes()));
      jdbc.update("delete from operations.recipe_draft_items where organization_id = :org and recipe_id = :recipe", params);
      jdbc.update("delete from operations.recipe_draft_steps where organization_id = :org and recipe_id = :recipe", params);
      insertContent(organizationId, recipeId, null, draft);
    } catch (DataAccessException exception) {
      throw RecipeSqlErrors.translate(exception);
    }
  }

  @Override
  public void insertVersion(UUID organizationId, UUID recipeId, int number, RecipeContent content, Instant publishedAt,
      UUID publishedBy, String correlationId) {
    try {
      jdbc.update("""
          insert into operations.recipe_versions
            (organization_id, recipe_id, number, yield_quantity, yield_unit, notes, published_at, published_by, correlation_id)
          values (:org, :recipe, :number, :quantity, :unit, :notes, :published, :by, :correlation)
          """, new MapSqlParameterSource("org", organizationId)
          .addValue("recipe", recipeId)
          .addValue("number", number)
          .addValue("quantity", content.yield().quantity())
          .addValue("unit", content.yield().unit().name())
          .addValue("notes", content.notes())
          .addValue("published", Timestamp.from(publishedAt))
          .addValue("by", publishedBy)
          .addValue("correlation", correlationId != null && correlationId.matches("[A-Za-z0-9-]{1,64}") ? correlationId : null));
      insertContent(organizationId, recipeId, number, content);
    } catch (DataAccessException exception) {
      throw RecipeSqlErrors.translate(exception);
    }
  }

  /** Itens e passos do rascunho (version nula) ou de uma versão publicada, na ordem dada. */
  private void insertContent(UUID organizationId, UUID recipeId, Integer version, RecipeContent content) {
    String items = version == null
        ? """
          insert into operations.recipe_draft_items
            (organization_id, recipe_id, position, ingredient_id, quantity, quantity_unit, canonical_quantity)
          values (:org, :recipe, :position, :ingredient, :quantity, :unit, :canonical)
          """
        : """
          insert into operations.recipe_version_items
            (organization_id, recipe_id, version_number, position, ingredient_id, quantity, quantity_unit, canonical_quantity)
          values (:org, :recipe, :version, :position, :ingredient, :quantity, :unit, :canonical)
          """;
    String steps = version == null
        ? """
          insert into operations.recipe_draft_steps (organization_id, recipe_id, position, instruction)
          values (:org, :recipe, :position, :instruction)
          """
        : """
          insert into operations.recipe_version_steps (organization_id, recipe_id, version_number, position, instruction)
          values (:org, :recipe, :version, :position, :instruction)
          """;
    for (int position = 0; position < content.items().size(); position++) {
      RecipeContent.Item item = content.items().get(position);
      jdbc.update(items, new MapSqlParameterSource("org", organizationId)
          .addValue("recipe", recipeId)
          .addValue("version", version)
          .addValue("position", position)
          .addValue("ingredient", item.ingredientId())
          .addValue("quantity", item.quantity())
          .addValue("unit", item.unit().name())
          .addValue("canonical", item.canonicalQuantity()));
    }
    for (int position = 0; position < content.steps().size(); position++) {
      jdbc.update(steps, new MapSqlParameterSource("org", organizationId)
          .addValue("recipe", recipeId)
          .addValue("version", version)
          .addValue("position", position)
          .addValue("instruction", content.steps().get(position)));
    }
  }

  @Override
  public Optional<RecipeView> view(UUID organizationId, UUID id) {
    return jdbc.query(HEADER + " where r.organization_id = :org and r.id = :id",
        new MapSqlParameterSource("org", organizationId).addValue("id", id), (rs, row) -> {
          RecipeYield yield = yieldOf(rs, "draft_yield_quantity", "draft_yield_unit");
          return new RecipeView(
              rs.getObject("id", UUID.class),
              rs.getObject("organization_id", UUID.class),
              rs.getString("name"),
              rs.getString("description"),
              rs.getObject("product_id", UUID.class),
              rs.getString("product_name"),
              rs.getString("product_status"),
              RecipeStatus.valueOf(rs.getString("status")),
              (Integer) rs.getObject("current_version"),
              instant(rs, "published_at"),
              rs.getBoolean("draft_dirty"),
              new ContentView(yield, List.of(), List.of(), rs.getString("draft_notes")),
              rs.getTimestamp("created_at").toInstant(),
              rs.getTimestamp("updated_at").toInstant(),
              rs.getLong("version"));
        }).stream().findFirst().map(view -> new RecipeView(view.id(), view.organizationId(), view.name(),
            view.description(), view.productId(), view.productName(), view.productStatus(), view.status(),
            view.currentVersion(), view.publishedAt(), view.unpublishedChanges(),
            new ContentView(view.draft().yield(), items(organizationId, id, null), steps(organizationId, id, null),
                view.draft().notes()),
            view.createdAt(), view.updatedAt(), view.version()));
  }

  @Override
  public Page<RecipeListView> list(UUID organizationId, RecipeQuery query) {
    MapSqlParameterSource params = new MapSqlParameterSource("org", organizationId);
    StringBuilder where = new StringBuilder(" where r.organization_id = :org");
    if (query.status() != null) {
      where.append(" and r.status = :status");
      params.addValue("status", query.status().name());
    }
    if (query.productLink() != null) {
      where.append(switch (query.productLink()) {
        case LINKED -> " and r.product_id is not null";
        case UNLINKED -> " and r.product_id is null";
      });
    }
    if (query.productId() != null) {
      where.append(" and r.product_id = :product");
      params.addValue("product", query.productId());
    }
    if (query.search() != null) {
      where.append(" and (r.name_key like :search escape '\\' or lower(coalesce(p.name, '')) like :search escape '\\')");
      params.addValue("search", "%" + RecipeSqlErrors.escapeLike(query.search().toLowerCase(Locale.ROOT)) + "%");
    }
    String direction = query.direction() == Direction.DESC ? "desc" : "asc";
    String order = switch (query.sort()) {
      case NAME -> " order by r.name_key " + direction + ", r.id asc";
      case UPDATED_AT -> " order by r.updated_at " + direction + ", r.id asc";
      case CREATED_AT -> " order by r.created_at " + direction + ", r.id asc";
    };
    String from = """
         from operations.recipes r
         left join operations.products p on p.id = r.product_id and p.organization_id = r.organization_id
        """;
    Long total = jdbc.queryForObject("select count(*)" + from + where, params, Long.class);
    params.addValue("limit", query.size()).addValue("offset", (long) query.page() * query.size());
    List<RecipeListView> items = jdbc.query("""
        select r.id, r.organization_id, r.name, r.description, r.product_id, r.status, r.current_version, r.published_at,
               r.draft_dirty, r.created_at, r.updated_at, r.version, p.name as product_name, p.status as product_status,
               (select count(*) from operations.recipe_draft_items d
                 where d.organization_id = r.organization_id and d.recipe_id = r.id) as draft_items
        """ + from + where + order + " limit :limit offset :offset", params, (rs, row) -> new RecipeListView(
            rs.getObject("id", UUID.class),
            rs.getObject("organization_id", UUID.class),
            rs.getString("name"),
            rs.getString("description"),
            rs.getObject("product_id", UUID.class),
            rs.getString("product_name"),
            rs.getString("product_status"),
            RecipeStatus.valueOf(rs.getString("status")),
            (Integer) rs.getObject("current_version"),
            instant(rs, "published_at"),
            rs.getBoolean("draft_dirty"),
            rs.getInt("draft_items"),
            rs.getTimestamp("created_at").toInstant(),
            rs.getTimestamp("updated_at").toInstant(),
            rs.getLong("version")));
    return new Page<>(items, query.page(), query.size(), total == null ? 0 : total);
  }

  @Override
  public Page<VersionListView> versions(UUID organizationId, UUID recipeId, int page, int size) {
    var params = new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId);
    Long total = jdbc.queryForObject(
        "select count(*) from operations.recipe_versions where organization_id = :org and recipe_id = :recipe", params, Long.class);
    params.addValue("limit", size).addValue("offset", (long) page * size);
    List<VersionListView> items = jdbc.query("""
        select v.number, v.published_at, v.published_by, v.yield_quantity, v.yield_unit,
               (v.number = r.current_version) as current,
               (select count(*) from operations.recipe_version_items i
                 where i.organization_id = v.organization_id and i.recipe_id = v.recipe_id
                   and i.version_number = v.number) as item_count
          from operations.recipe_versions v
          join operations.recipes r on r.id = v.recipe_id and r.organization_id = v.organization_id
         where v.organization_id = :org and v.recipe_id = :recipe
         order by v.number desc
         limit :limit offset :offset
        """, params, (rs, row) -> new VersionListView(
            rs.getInt("number"),
            rs.getBoolean("current"),
            rs.getTimestamp("published_at").toInstant(),
            rs.getObject("published_by", UUID.class),
            rs.getInt("item_count"),
            yieldOf(rs, "yield_quantity", "yield_unit")));
    return new Page<>(items, page, size, total == null ? 0 : total);
  }

  @Override
  public Optional<VersionView> version(UUID organizationId, UUID recipeId, int number) {
    return jdbc.query("""
        select v.number, v.published_at, v.published_by, v.yield_quantity, v.yield_unit, v.notes,
               (v.number = r.current_version) as current
          from operations.recipe_versions v
          join operations.recipes r on r.id = v.recipe_id and r.organization_id = v.organization_id
         where v.organization_id = :org and v.recipe_id = :recipe and v.number = :number
        """, new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId).addValue("number", number),
        (rs, row) -> new VersionView(recipeId, rs.getInt("number"), rs.getBoolean("current"),
            rs.getTimestamp("published_at").toInstant(), rs.getObject("published_by", UUID.class),
            new ContentView(yieldOf(rs, "yield_quantity", "yield_unit"), List.of(), List.of(), rs.getString("notes"))))
        .stream().findFirst()
        .map(view -> new VersionView(view.recipeId(), view.number(), view.current(), view.publishedAt(), view.publishedBy(),
            new ContentView(view.content().yield(), items(organizationId, recipeId, number),
                steps(organizationId, recipeId, number), view.content().notes())));
  }

  @Override
  public RecipeSummary summary(UUID organizationId) {
    return jdbc.queryForObject("""
        select count(*) filter (where status = 'ACTIVE') as active,
               count(*) filter (where status = 'ARCHIVED') as archived,
               count(*) filter (where status = 'ACTIVE' and current_version is not null) as published,
               count(*) filter (where status = 'ACTIVE' and product_id is null) as without_product,
               count(*) filter (where status = 'ACTIVE' and draft_dirty) as unpublished,
               (select count(*) from operations.products p
                 where p.organization_id = :org and p.status = 'ACTIVE'
                   and not exists (select 1 from operations.recipes x
                                    where x.organization_id = p.organization_id and x.product_id = p.id
                                      and x.status = 'ACTIVE')) as products_without
          from operations.recipes where organization_id = :org
        """, new MapSqlParameterSource("org", organizationId), (rs, row) -> new RecipeSummary(
            rs.getLong("active"), rs.getLong("archived"), rs.getLong("published"), rs.getLong("without_product"),
            rs.getLong("products_without"), rs.getLong("unpublished")));
  }

  private List<ItemView> items(UUID organizationId, UUID recipeId, Integer version) {
    String table = version == null ? "operations.recipe_draft_items" : "operations.recipe_version_items";
    String filter = version == null ? "" : " and x.version_number = :version";
    return jdbc.query("""
        select x.ingredient_id, i.name as ingredient_name, i.status as ingredient_status, i.measurement_dimension,
               x.quantity, x.quantity_unit, x.canonical_quantity
          from %s x
          join operations.ingredients i on i.id = x.ingredient_id and i.organization_id = x.organization_id
         where x.organization_id = :org and x.recipe_id = :recipe%s
         order by x.position
        """.formatted(table, filter),
        new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId).addValue("version", version),
        (rs, row) -> new ItemView(
            rs.getObject("ingredient_id", UUID.class),
            rs.getString("ingredient_name"),
            "ARCHIVED".equals(rs.getString("ingredient_status")),
            MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
            rs.getBigDecimal("quantity"),
            MeasurementUnit.valueOf(rs.getString("quantity_unit")),
            rs.getBigDecimal("canonical_quantity")));
  }

  private List<String> steps(UUID organizationId, UUID recipeId, Integer version) {
    String sql = version == null
        ? "select instruction from operations.recipe_draft_steps where organization_id = :org and recipe_id = :recipe"
            + " order by position"
        : "select instruction from operations.recipe_version_steps where organization_id = :org and recipe_id = :recipe"
            + " and version_number = :version order by position";
    return jdbc.queryForList(sql,
        new MapSqlParameterSource("org", organizationId).addValue("recipe", recipeId).addValue("version", version),
        String.class);
  }

  private static RecipeYield yieldOf(ResultSet rs, String quantity, String unit) throws SQLException {
    BigDecimal amount = rs.getBigDecimal(quantity);
    return amount == null ? null : new RecipeYield(amount, RecipeYield.Unit.valueOf(rs.getString(unit)));
  }

  private static Instant instant(ResultSet rs, String column) throws SQLException {
    Timestamp value = rs.getTimestamp(column);
    return value == null ? null : value.toInstant();
  }

  private static MapSqlParameterSource params(Recipe recipe) {
    return new MapSqlParameterSource("id", recipe.id())
        .addValue("org", recipe.organizationId())
        .addValue("name", recipe.name())
        .addValue("key", recipe.nameKey())
        .addValue("description", recipe.description())
        .addValue("product", recipe.productId())
        .addValue("status", recipe.status().name())
        .addValue("current", recipe.currentVersion())
        .addValue("published", recipe.publishedAt() == null ? null : Timestamp.from(recipe.publishedAt()))
        .addValue("dirty", recipe.draftDirty())
        .addValue("updated", Timestamp.from(recipe.updatedAt()))
        .addValue("version", recipe.version());
  }
}
