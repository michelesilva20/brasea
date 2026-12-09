package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategory;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategoryName;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class UpdateIngredientCategory {

  /** name nulo mantém o nome; descriptionPresent falso mantém a descrição. */
  public record Command(String name, boolean descriptionPresent, String description) {}

  private final IngredientAccess access;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;

  public UpdateIngredientCategory(IngredientAccess access, IngredientCategoryStore categories, IngredientAuditLog audit) {
    this.access = access;
    this.categories = categories;
    this.audit = audit;
  }

  public CategoryView execute(IngredientRequest request, UUID categoryId, Long expectedVersion, Command command) {
    IngredientSupport.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      IngredientCategory category =
          categories.find(tenant.organizationId(), categoryId).orElseThrow(IngredientFailure::categoryNotFound);
      IngredientSupport.requireVersion(expectedVersion, category.version());
      Instant now = access.now();
      var changed = category.update(
          command.name() == null ? null : new IngredientCategoryName(command.name()),
          command.descriptionPresent(), command.description(), now);
      if (!changed.isEmpty()) {
        if (!categories.update(category, expectedVersion)) {
          throw IngredientFailure.versionConflict();
        }
        audit.record(IngredientSupport.audit(
            tenant, "INGREDIENT_CATEGORY", category.id(), "INGREDIENT_CATEGORY_UPDATED", changed, now));
      }
      return categories.view(tenant.organizationId(), categoryId).orElseThrow(IngredientFailure::categoryNotFound);
    });
  }
}
