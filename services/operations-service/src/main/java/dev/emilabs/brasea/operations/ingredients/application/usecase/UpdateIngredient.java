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
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientCode;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientName;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class UpdateIngredient {

  /**
   * name e baseUnit nulos mantêm o valor. Os indicadores "present" dizem se o campo veio no
   * corpo; nulo com present verdadeiro limpa código, categoria ou descrição.
   */
  public record Command(
      String name,
      boolean codePresent, String code,
      boolean categoryPresent, UUID categoryId,
      boolean descriptionPresent, String description,
      String baseUnit) {}

  private final IngredientAccess access;
  private final IngredientStore ingredients;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;

  public UpdateIngredient(
      IngredientAccess access, IngredientStore ingredients, IngredientCategoryStore categories, IngredientAuditLog audit) {
    this.access = access;
    this.ingredients = ingredients;
    this.categories = categories;
    this.audit = audit;
  }

  public IngredientView execute(IngredientRequest request, UUID ingredientId, Long expectedVersion, Command command) {
    IngredientSupport.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      Ingredient ingredient =
          ingredients.find(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
      IngredientSupport.requireVersion(expectedVersion, ingredient.version());
      var changes = new Ingredient.Changes(
          command.name() == null ? null : new IngredientName(command.name()),
          command.codePresent(), command.codePresent() ? IngredientCode.optional(command.code()) : null,
          command.categoryPresent(), command.categoryId(),
          command.descriptionPresent(), command.description(),
          command.baseUnit() == null ? null : MeasurementUnit.parse(command.baseUnit()));
      if (command.categoryPresent() && command.categoryId() != null
          && !Objects.equals(command.categoryId(), ingredient.categoryId())) {
        var category = categories.find(tenant.organizationId(), command.categoryId())
            .orElseThrow(IngredientFailure::categoryNotFound);
        if (ingredient.status() == IngredientStatus.ACTIVE) {
          category.requireAcceptsIngredients();
        }
      }
      Instant now = access.now();
      var changed = ingredient.update(changes, now);
      if (!changed.isEmpty()) {
        if (!ingredients.update(ingredient, expectedVersion)) {
          throw IngredientFailure.versionConflict();
        }
        audit.record(IngredientSupport.audit(tenant, "INGREDIENT", ingredient.id(), "INGREDIENT_UPDATED", changed, now));
      }
      return ingredients.view(tenant.organizationId(), ingredientId).orElseThrow(IngredientFailure::ingredientNotFound);
    });
  }
}
