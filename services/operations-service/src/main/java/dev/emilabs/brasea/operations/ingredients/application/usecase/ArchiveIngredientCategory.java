package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategory;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Arquiva a categoria somente sem ingredientes ativos (INGREDIENT_CATEGORY_IN_USE). Não arquiva
 * nem exclui ingredientes em cascata. A corrida com a associação de ingredientes é fechada no
 * banco pelo gatilho {@code ingredient_categories_archive_guard} e pelo FOR SHARE do gatilho de
 * ingredientes.
 */
@Component
public class ArchiveIngredientCategory {

  private final IngredientAccess access;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;

  public ArchiveIngredientCategory(IngredientAccess access, IngredientCategoryStore categories, IngredientAuditLog audit) {
    this.access = access;
    this.categories = categories;
    this.audit = audit;
  }

  public CategoryView execute(IngredientRequest request, UUID categoryId, Long expectedVersion) {
    IngredientSupport.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      IngredientCategory category =
          categories.find(tenant.organizationId(), categoryId).orElseThrow(IngredientFailure::categoryNotFound);
      IngredientSupport.requireVersion(expectedVersion, category.version());
      Instant now = access.now();
      var changed = category.archive(categories.countActiveIngredients(tenant.organizationId(), categoryId), now);
      if (!changed.isEmpty()) {
        if (!categories.update(category, expectedVersion)) {
          throw IngredientFailure.versionConflict();
        }
        audit.record(IngredientSupport.audit(
            tenant, "INGREDIENT_CATEGORY", category.id(), "INGREDIENT_CATEGORY_ARCHIVED", changed, now));
      }
      return categories.view(tenant.organizationId(), categoryId).orElseThrow(IngredientFailure::categoryNotFound);
    });
  }
}
