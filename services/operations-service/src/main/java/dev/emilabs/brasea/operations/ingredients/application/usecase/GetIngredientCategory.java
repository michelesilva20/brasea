package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class GetIngredientCategory {

  private final IngredientAccess access;
  private final IngredientCategoryStore categories;

  public GetIngredientCategory(IngredientAccess access, IngredientCategoryStore categories) {
    this.access = access;
    this.categories = categories;
  }

  public CategoryView execute(IngredientRequest request, UUID categoryId) {
    return access.read(request, tenant ->
        categories.view(tenant.organizationId(), categoryId).orElseThrow(IngredientFailure::categoryNotFound));
  }
}
