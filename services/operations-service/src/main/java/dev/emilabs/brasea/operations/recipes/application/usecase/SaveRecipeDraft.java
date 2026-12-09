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
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.ItemInput;
import dev.emilabs.brasea.operations.recipes.domain.RecipeYield;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Substitui o rascunho inteiro (If-Match obrigatório). Ingredientes precisam existir na
 * organização, estar ativos e usar unidade da sua dimensão. Sem mudança efetiva, nada é
 * gravado e a versão da ficha não avança.
 */
@Component
public class SaveRecipeDraft {

  /** yieldQuantity e yieldUnit nulos juntos = sem rendimento. */
  public record Command(String yieldQuantity, String yieldUnit, List<ItemInput> items, List<String> steps, String notes) {}

  private final RecipeAccess access;
  private final RecipeStore recipes;
  private final RecipeReferences references;
  private final RecipeAuditLog audit;

  public SaveRecipeDraft(RecipeAccess access, RecipeStore recipes, RecipeReferences references, RecipeAuditLog audit) {
    this.access = access;
    this.recipes = recipes;
    this.references = references;
    this.audit = audit;
  }

  public RecipeView execute(RecipeRequest request, UUID recipeId, Long expectedVersion, Command command) {
    RecipeAccess.requireExpectedVersion(expectedVersion);
    RecipeYield yield = command.yieldQuantity() == null && command.yieldUnit() == null
        ? null : RecipeYield.parse(command.yieldQuantity(), command.yieldUnit());
    List<ItemInput> items = command.items() == null ? List.of() : command.items();
    return access.manage(request, tenant -> {
      Recipe recipe = recipes.find(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      RecipeAccess.requireVersion(expectedVersion, recipe.version());
      recipe.requireActive();
      var ids = new LinkedHashSet<UUID>();
      items.stream().filter(Objects::nonNull).map(ItemInput::ingredientId).filter(Objects::nonNull).forEach(ids::add);
      var ingredients = RecipeLinks.requireIngredients(references, tenant.organizationId(), ids);
      RecipeContent draft = RecipeContent.draft(yield, items, command.steps(), command.notes(), ingredients);
      boolean changed = !draft.sameAs(recipes.draft(tenant.organizationId(), recipeId));
      Instant now = access.now();
      var fields = recipe.draftSaved(changed, now);
      if (!fields.isEmpty()) {
        if (!recipes.update(recipe, expectedVersion)) {
          throw RecipeFailure.versionConflict();
        }
        recipes.replaceDraft(tenant.organizationId(), recipeId, draft);
        audit.record(RecipeAccess.audit(tenant, recipe.id(), "RECIPE_DRAFT_SAVED", fields, null, now));
      }
      return recipes.view(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
    });
  }
}
