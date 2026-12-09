package dev.emilabs.brasea.operations.ingredients.application.usecase;

import dev.emilabs.brasea.operations.ingredients.application.IngredientAccess;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Created;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientSupport;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientAuditLog;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientCategoryStore;
import dev.emilabs.brasea.operations.ingredients.application.port.IngredientPorts.IngredientIdempotency;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategory;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategoryName;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Cria categoria de ingredientes com Idempotency-Key obrigatória (mesma semântica do catálogo). */
@Component
public class CreateIngredientCategory {

  public static final String OPERATION = "CREATE_INGREDIENT_CATEGORY";

  public record Command(String name, String description) {}

  private final IngredientAccess access;
  private final IngredientCategoryStore categories;
  private final IngredientAuditLog audit;
  private final IngredientIdempotency idempotency;

  public CreateIngredientCategory(
      IngredientAccess access, IngredientCategoryStore categories, IngredientAuditLog audit,
      IngredientIdempotency idempotency) {
    this.access = access;
    this.categories = categories;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<CategoryView> execute(IngredientRequest request, String idempotencyKey, Command command) {
    String key = IngredientSupport.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      IngredientCategoryName name = new IngredientCategoryName(command.name());
      String description = IngredientText.description(command.description(), IngredientRuleViolation::category);
      String hash = IngredientSupport.fingerprint(OPERATION, name.value(), description);
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof IngredientIdempotency.Mismatch) {
        throw IngredientFailure.idempotencyConflict();
      }
      if (claim instanceof IngredientIdempotency.Replay replay) {
        CategoryView view = categories.view(tenant.organizationId(), replay.resourceId())
            .orElseThrow(IngredientFailure::idempotencyConflict);
        return new Created<>(view, true);
      }
      IngredientCategory category =
          IngredientCategory.create(UUID.randomUUID(), tenant.organizationId(), name, description, now);
      categories.insert(category);
      var fields = new LinkedHashSet<>(List.of("name", "status"));
      if (description != null) {
        fields.add("description");
      }
      audit.record(IngredientSupport.audit(
          tenant, "INGREDIENT_CATEGORY", category.id(), "INGREDIENT_CATEGORY_CREATED", fields, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, category.id(), 201);
      return new Created<>(categories.view(tenant.organizationId(), category.id()).orElseThrow(), false);
    });
  }
}
