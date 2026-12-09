package dev.emilabs.brasea.operations.recipes.adapter.out.persistence;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ProductRef;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeReferences;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.IngredientRef;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * Leitura de ingredientes e produtos da organização, no mesmo banco e transação (mesmo padrão
 * de Inventory). Só SELECT; os gatilhos da V5 repetem as regras de ingrediente ativo,
 * unidade compatível e produto ativo no banco.
 */
@Repository
class JdbcRecipeReferences implements RecipeReferences {

  private final NamedParameterJdbcTemplate jdbc;

  JdbcRecipeReferences(NamedParameterJdbcTemplate jdbc) {
    this.jdbc = jdbc;
  }

  @Override
  public Map<UUID, IngredientRef> ingredients(UUID organizationId, Collection<UUID> ids) {
    Map<UUID, IngredientRef> found = new HashMap<>();
    if (ids.isEmpty()) {
      return found;
    }
    jdbc.query("""
        select id, measurement_dimension, status from operations.ingredients
         where organization_id = :org and id in (:ids)
        """, new MapSqlParameterSource("org", organizationId).addValue("ids", ids), rs -> {
          UUID id = rs.getObject("id", UUID.class);
          found.put(id, new IngredientRef(id, MeasurementDimension.valueOf(rs.getString("measurement_dimension")),
              "ARCHIVED".equals(rs.getString("status"))));
        });
    return found;
  }

  @Override
  public Optional<ProductRef> product(UUID organizationId, UUID id) {
    return jdbc.query("select id, status from operations.products where organization_id = :org and id = :id",
        new MapSqlParameterSource("org", organizationId).addValue("id", id),
        (rs, row) -> new ProductRef(rs.getObject("id", UUID.class), "ARCHIVED".equals(rs.getString("status"))))
        .stream().findFirst();
  }
}
