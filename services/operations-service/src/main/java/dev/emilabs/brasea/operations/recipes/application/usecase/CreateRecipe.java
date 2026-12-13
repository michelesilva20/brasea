package dev.emilabs.brasea.operations.recipes.application.usecase;

import dev.emilabs.brasea.operations.recipes.application.RecipeAccess;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeLinks;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Created;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeAuditLog;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeIdempotency;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeReferences;
import dev.emilabs.brasea.operations.recipes.application.port.RecipePorts.RecipeStore;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import dev.emilabs.brasea.operations.recipes.domain.RecipeText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

/**
 * Cria a ficha técnica com rascunho vazio e Idempotency-Key obrigatória. A chave é reivindicada
 * na transação; uma falha posterior faz rollback da reivindicação. A repetição acontece depois
 * de nova autorização e devolve a representação atual da ficha criada.
 */
@Component
public class CreateRecipe {

  public static final String OPERATION = "CREATE_RECIPE";

  public record Command(String name, String description, UUID productId) {}

  private final RecipeAccess access;
  private final RecipeStore recipes;
  private final RecipeReferences references;
  private final RecipeAuditLog audit;
  private final RecipeIdempotency idempotency;

  public CreateRecipe(
      RecipeAccess access, RecipeStore recipes, RecipeReferences references, RecipeAuditLog audit,
      RecipeIdempotency idempotency) {
    this.access = access;
    this.recipes = recipes;
    this.references = references;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<RecipeView> execute(RecipeRequest request, String idempotencyKey, Command command) {
    String key = RecipeAccess.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      String name = RecipeText.name(command.name());
      String description = RecipeText.description(command.description());
      String hash = RecipeAccess.fingerprint(OPERATION, RecipeText.key(name), description,
          command.productId() == null ? null : command.productId().toString());
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof RecipeIdempotency.Mismatch) {
        throw RecipeFailure.idempotencyConflict();
      }
      if (claim instanceof RecipeIdempotency.Replay replay) {
        RecipeView view = recipes.view(tenant.organizationId(), replay.resourceId())
            .orElseThrow(RecipeFailure::idempotencyConflict);
        return new Created<>(view, view.version(), true);
      }
      RecipeLinks.requireLinkableProduct(references, tenant.organizationId(), command.productId());
      Recipe recipe = Recipe.create(UUID.randomUUID(), tenant.organizationId(), name, description, command.productId(), now);
      recipes.insert(recipe);
      var fields = new LinkedHashSet<>(List.of("name", "status"));
      if (description != null) {
        fields.add("description");
      }
      if (command.productId() != null) {
        fields.add("productId");
      }
      audit.record(RecipeAccess.audit(tenant, recipe.id(), "RECIPE_CREATED", fields, null, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, recipe.id(), null, 201);
      RecipeView view = recipes.view(tenant.organizationId(), recipe.id()).orElseThrow();
      return new Created<>(view, view.version(), false);
    });
  }
}
