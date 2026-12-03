package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Page;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import org.springframework.stereotype.Component;

@Component
public class ListIngredients {

  private final IngredientAccess access;
  private final IngredientStore ingredients;

  public ListIngredients(IngredientAccess access, IngredientStore ingredients) {
    this.access = access;
    this.ingredients = ingredients;
  }

  public Page<IngredientView> execute(IngredientRequest request, IngredientQuery query) {
    return access.read(request, tenant -> ingredients.list(tenant.organizationId(), query));
  }
}
