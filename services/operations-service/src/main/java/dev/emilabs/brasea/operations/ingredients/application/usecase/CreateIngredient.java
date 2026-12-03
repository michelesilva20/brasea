package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Created;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientIdempotency;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientStore;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientCode;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientName;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Cria ingrediente com Idempotency-Key obrigatória. A chave é reivindicada na transação; uma
 * falha posterior faz rollback da reivindicação. A repetição só acontece depois de nova
 * autorização no Identity e devolve a representação atual do recurso criado.
 */
@Component
public class CreateIngredient {

  public static final String OPERATION = "CREATE_INGREDIENT";

  public record Command(String name, String code, UUID categoryId, String description, String dimension, String baseUnit) {}

  private final IngredientAccess access;
  private final IngredientStore ingredients;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;
  private final IngredientIdempotency idempotency;

  public CreateIngredient(
      IngredientAccess access, IngredientStore ingredients, IngredientCategoryStore categories, IngredientAuditLog audit,
      IngredientIdempotency idempotency) {
    this.access = access;
    this.ingredients = ingredients;
    this.categories = categories;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<IngredientView> execute(IngredientRequest request, String idempotencyKey, Command command) {
    String key = IngredientSupport.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      IngredientName name = new IngredientName(command.name());
      IngredientCode code = IngredientCode.optional(command.code());
      String description = IngredientText.description(command.description(), IngredientRuleViolation::ingredient);
      MeasurementDimension dimension = MeasurementDimension.parse(command.dimension());
      MeasurementUnit baseUnit = MeasurementUnit.parse(command.baseUnit());
      if (baseUnit.dimension() != dimension) {
        throw IngredientRuleViolation.incompatibleUnit(
            "A unidade base " + baseUnit.name() + " não pertence à dimensão " + dimension.name() + ".");
      }
      String hash = IngredientSupport.fingerprint(OPERATION, name.value(), code == null ? null : code.value(),
          command.categoryId() == null ? null : command.categoryId().toString(), description, dimension.name(),
          baseUnit.name());
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof IngredientIdempotency.Mismatch) {
        throw IngredientFailure.idempotencyConflict();
      }
      if (claim instanceof IngredientIdempotency.Replay replay) {
        IngredientView view = ingredients.view(tenant.organizationId(), replay.resourceId())
            .orElseThrow(IngredientFailure::idempotencyConflict);
        return new Created<>(view, true);
      }
      if (command.categoryId() != null) {
        categories.find(tenant.organizationId(), command.categoryId())
            .orElseThrow(IngredientFailure::categoryNotFound)
            .requireAcceptsIngredients();
      }
      Ingredient ingredient = Ingredient.create(UUID.randomUUID(), tenant.organizationId(), command.categoryId(), name,
          description, code, dimension, baseUnit, now);
      ingredients.insert(ingredient);
      var fields = new LinkedHashSet<>(List.of("name", "measurementDimension", "baseUnit", "status"));
      if (code != null) {
        fields.add("code");
      }
      if (command.categoryId() != null) {
        fields.add("categoryId");
      }
      if (description != null) {
        fields.add("description");
      }
      audit.record(IngredientSupport.audit(tenant, "INGREDIENT", ingredient.id(), "INGREDIENT_CREATED", fields, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, ingredient.id(), 201);
      return new Created<>(ingredients.view(tenant.organizationId(), ingredient.id()).orElseThrow(), false);
    });
  }
}
