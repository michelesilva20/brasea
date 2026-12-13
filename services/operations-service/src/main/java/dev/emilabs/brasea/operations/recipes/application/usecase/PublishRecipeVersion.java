package dev.emilabs.brasea.operations.recipes.application.usecase;

import dev.emilabs.brasea.operations.recipes.application.RecipeAccess;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeLinks;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Created;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionView;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeAuditLog;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeIdempotency;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeReferences;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeStore;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent;
import dev.emilabs.brasea.operations.recipes.domain.RecipeRuleViolation;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Publica o rascunho como nova versão imutável e a torna corrente (P3). Exige Idempotency-Key
 * e If-Match: publica exatamente o rascunho que foi lido. A ficha é bloqueada (FOR UPDATE)
 * antes do número da versão ser calculado; a chave primária (ficha, número) repete a garantia.
 * Ingredientes arquivados depois de entrarem no rascunho impedem a publicação (P7).
 */
@Component
public class PublishRecipeVersion {

  public static final String OPERATION = "PUBLISH_RECIPE_VERSION";

  private final RecipeAccess access;
  private final RecipeStore recipes;
  private final RecipeReferences references;
  private final RecipeAuditLog audit;
  private final RecipeIdempotency idempotency;

  public PublishRecipeVersion(
      RecipeAccess access, RecipeStore recipes, RecipeReferences references, RecipeAuditLog audit,
      RecipeIdempotency idempotency) {
    this.access = access;
    this.recipes = recipes;
    this.references = references;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<VersionView> execute(RecipeRequest request, UUID recipeId, String idempotencyKey, Long expectedVersion) {
    String key = RecipeAccess.requireIdempotencyKey(idempotencyKey);
    RecipeAccess.requireExpectedVersion(expectedVersion);
    return access.manage(request, tenant -> {
      String hash = RecipeAccess.fingerprint(OPERATION, recipeId.toString(), Long.toString(expectedVersion));
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof RecipeIdempotency.Mismatch) {
        throw RecipeFailure.idempotencyConflict();
      }
      if (claim instanceof RecipeIdempotency.Replay replay) {
        VersionView view = recipes.version(tenant.organizationId(), replay.resourceId(), replay.resourceNumber())
            .orElseThrow(RecipeFailure::idempotencyConflict);
        long current = recipes.find(tenant.organizationId(), recipeId).map(Recipe::version).orElse(expectedVersion);
        return new Created<>(view, current, true);
      }
      Recipe recipe = recipes.lock(tenant.organizationId(), recipeId).orElseThrow(RecipeFailure::recipeNotFound);
      RecipeAccess.requireVersion(expectedVersion, recipe.version());
      RecipeContent draft = recipes.draft(tenant.organizationId(), recipeId);
      var ingredients = RecipeLinks.requireIngredients(references, tenant.organizationId(), draft.ingredientIds());
      if (ingredients.values().stream().anyMatch(RecipeContent.IngredientRef::archived)) {
        throw RecipeRuleViolation.ingredientArchived();
      }
      int number = recipe.publish(draft, now);
      if (!recipes.update(recipe, expectedVersion)) {
        throw RecipeFailure.versionConflict();
      }
      recipes.insertVersion(tenant.organizationId(), recipeId, number, draft, recipe.publishedAt(), tenant.profileId(),
          tenant.correlationId());
      audit.record(RecipeAccess.audit(tenant, recipeId, "RECIPE_VERSION_PUBLISHED", Set.of("currentVersion"), number, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, recipeId, number, 201);
      return new Created<>(recipes.version(tenant.organizationId(), recipeId, number).orElseThrow(), recipe.version(), false);
    });
  }
}
