package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reativa o ingrediente. A categoria atual, quando houver, precisa estar ativa. */
@Component
public class ReactivateIngredient {

  private final IngredientAccess access;
  private final IngredientStore ingredients;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;

  public ReactivateIngredient(
      IngredientAccess access, IngredientStore ingredients, IngredientCategoryStore categories, IngredientAuditLog audit) {
    this.access = access;
    this.ingredients = ingredients;
    this.categories = categories;
    this.audit = audit;
  }

  public IngredientView execute(IngredientRequest request, UUID ingredientId, Long expectedVersion) {
    IngredientSupport.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      Ingredient ingredient =
          ingredients.find(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
      IngredientSupport.requireVersion(expectedVersion, ingredient.version());
      Instant now = access.now();
      var changed = ingredient.reactivate(now);
      if (!changed.isEmpty()) {
        if (ingredient.categoryId() != null) {
          categories.find(tenant.organizationId(), ingredient.categoryId())
              .orElseThrow(IngredientFailure::categoryNotFound)
              .requireAcceptsIngredients();
        }
        if (!ingredients.update(ingredient, expectedVersion)) {
          throw IngredientFailure.versionConflict();
        }
        audit.record(IngredientSupport.audit(tenant, "INGREDIENT", ingredient.id(), "INGREDIENT_REACTIVATED", changed, now));
      }
      return ingredients.view(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
    });
  }
}
