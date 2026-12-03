package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class GetIngredient {

  private final IngredientAccess access;
  private final IngredientStore ingredients;

  public GetIngredient(IngredientAccess access, IngredientStore ingredients) {
    this.access = access;
    this.ingredients = ingredients;
  }

  public IngredientView execute(IngredientRequest request, UUID ingredientId) {
    return access.read(request, tenant ->
        ingredients.view(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound));
  }
}
