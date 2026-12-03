package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Page;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import org.springframework.stereotype.Component;

@Component
public class ListIngredientCategories {

  private final IngredientAccess access;
  private final IngredientCategoryStore categories;

  public ListIngredientCategories(IngredientAccess access, IngredientCategoryStore categories) {
    this.access = access;
    this.categories = categories;
  }

  public Page<CategoryView> execute(IngredientRequest request, CategoryQuery query) {
    return access.read(request, tenant -> categories.list(tenant.organizationId(), query));
  }
}
