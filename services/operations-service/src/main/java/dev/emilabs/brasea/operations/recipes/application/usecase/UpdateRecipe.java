package dev.emilabs.brasea.operations.recipes.application.usecase;

import dev.emilabs.brasea.operations.recipes.application.RecipeAccess;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeLinks;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeAuditLog;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeReferences;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeStore;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Atualiza nome, descrição e produto vinculado da ficha (If-Match obrigatório). */
@Component
public class UpdateRecipe {

  private final RecipeAccess access;
  private final RecipeStore recipes;
  private final RecipeReferences references;
  private final RecipeAuditLog audit;

  public UpdateRecipe(RecipeAccess access, RecipeStore recipes, RecipeReferences references, RecipeAuditLog audit) {
    this.access = access;
    this.recipes = recipes;
    this.references = references;
    this.audit = audit;
  }

  public RecipeView execute(RecipeRequest request, UUID recipeId, Long expectedVersion, Recipe.Changes changes) {
    RecipeAccess.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      Recipe recipe = recipes.find(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      RecipeAccess.requireVersion(expectedVersion, recipe.version());
      recipe.requireActive();
      if (changes.productPresent() && !Objects.equals(changes.productId(), recipe.productId())) {
        RecipeLinks.requireLinkableProduct(references, tenant.organizationId(), changes.productId());
      }
      Instant now = access.now();
      var changed = recipe.update(changes, now);
      if (!changed.isEmpty()) {
        if (!recipes.update(recipe, expectedVersion)) {
          throw RecipeFailure.versionConflict();
        }
        audit.record(RecipeAccess.audit(tenant, recipe.id(), "RECIPE_UPDATED", changed, null, now));
      }
      return recipes.view(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
    });
  }
}
