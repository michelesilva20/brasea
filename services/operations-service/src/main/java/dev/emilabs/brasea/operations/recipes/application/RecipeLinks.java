package dev.emilabs.brasea.operations.recipes.application;

import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeReferences;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.IngredientRef;
import dev.emilabs.brasea.operations.recipes.domain.RecipeRuleViolation;
import java.util.Collection;
import java.util.Map;
import java.util.UUID;

/** Resolução de produto e ingredientes referenciados por uma ficha, na mesma organização. */
public final class RecipeLinks {

  private RecipeLinks() {}

  /** Produto vinculável: existe na organização e está ativo (P2). A unicidade fica no banco. */
  public static void requireLinkableProduct(RecipeReferences references, UUID organizationId, UUID productId) {
    if (productId == null) {
      return;
    }
    var product = references.product(organizationId, productId).orElseThrow(RecipeFailure::productNotFound);
    if (product.archived()) {
      throw RecipeRuleViolation.productArchived();
    }
  }

  /** Todos os ingredientes pedidos existem na organização; arquivados seguem para o domínio. */
  public static Map<UUID, IngredientRef> requireIngredients(
      RecipeReferences references, UUID organizationId, Collection<UUID> ids) {
    if (ids.isEmpty()) {
      return Map.of();
    }
    Map<UUID, IngredientRef> found = references.ingredients(organizationId, ids);
    for (UUID id : ids) {
      if (id != null && !found.containsKey(id)) {
        throw RecipeFailure.ingredientNotFound();
      }
    }
    return found;
  }
}
