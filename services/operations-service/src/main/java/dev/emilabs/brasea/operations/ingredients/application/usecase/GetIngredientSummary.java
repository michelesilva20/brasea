package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientSummary;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import org.springframework.stereotype.Component;

/** Indicadores reais de ingredientes calculados no banco (contagem agregada, sem carregar linhas). */
@Component
public class GetIngredientSummary {

  private final IngredientAccess access;
  private final IngredientStore ingredients;

  public GetIngredientSummary(IngredientAccess access, IngredientStore ingredients) {
    this.access = access;
    this.ingredients = ingredients;
  }

  public IngredientSummary execute(IngredientRequest request) {
    return access.read(request, tenant -> ingredients.summary(tenant.organizationId()));
  }
}
