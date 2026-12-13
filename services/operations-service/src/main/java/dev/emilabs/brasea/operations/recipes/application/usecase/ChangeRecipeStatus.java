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
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Arquiva ou reativa a ficha. Sem exclusão física; versões publicadas permanecem consultáveis.
 * Ao reativar, o produto vinculado precisa continuar ativo e sem outra ficha ativa.
 */
@Component
public class ChangeRecipeStatus {

  private final RecipeAccess access;
  private final RecipeStore recipes;
  private final RecipeReferences references;
  private final RecipeAuditLog audit;

  public ChangeRecipeStatus(RecipeAccess access, RecipeStore recipes, RecipeReferences references, RecipeAuditLog audit) {
    this.access = access;
    this.recipes = recipes;
    this.references = references;
    this.audit = audit;
  }

  public RecipeView archive(RecipeRequest request, UUID recipeId, Long expectedVersion) {
    return change(request, recipeId, expectedVersion, false);
  }

  public RecipeView restore(RecipeRequest request, UUID recipeId, Long expectedVersion) {
    return change(request, recipeId, expectedVersion, true);
  }

  private RecipeView change(RecipeRequest request, UUID recipeId, Long expectedVersion, boolean activate) {
    RecipeAccess.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      Recipe recipe = recipes.find(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      RecipeAccess.requireVersion(expectedVersion, recipe.version());
      Instant now = access.now();
      Set<String> changed;
      if (activate) {
        changed = recipe.restoreActive(now);
        if (!changed.isEmpty()) {
          RecipeLinks.requireLinkableProduct(references, tenant.organizationId(), recipe.productId());
        }
      } else {
        changed = recipe.archive(now);
      }
      if (!changed.isEmpty()) {
        if (!recipes.update(recipe, expectedVersion)) {
          throw RecipeFailure.versionConflict();
        }
        audit.record(RecipeAccess.audit(
            tenant, recipe.id(), activate ? "RECIPE_RESTORED" : "RECIPE_ARCHIVED", changed, null, now));
      }
      return recipes.view(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
    });
  }
}
