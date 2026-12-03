package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Arquiva o ingrediente. Sem exclusão física. */
@Component
public class ArchiveIngredient {

  private final IngredientAccess access;
  private final IngredientStore ingredients;
  private final IngredientAuditLog audit;

  public ArchiveIngredient(IngredientAccess access, IngredientStore ingredients, IngredientAuditLog audit) {
    this.access = access;
    this.ingredients = ingredients;
    this.audit = audit;
  }

  public IngredientView execute(IngredientRequest request, UUID ingredientId, Long expectedVersion) {
    IngredientSupport.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      Ingredient ingredient =
          ingredients.find(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
      IngredientSupport.requireVersion(expectedVersion, ingredient.version());
      Instant now = access.now();
      var changed = ingredient.archive(now);
      if (!changed.isEmpty()) {
        if (!ingredients.update(ingredient, expectedVersion)) {
          throw IngredientFailure.versionConflict();
        }
        audit.record(IngredientSupport.audit(tenant, "INGREDIENT", ingredient.id(), "INGREDIENT_ARCHIVED", changed, now));
      }
      return ingredients.view(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
    });
  }
}
