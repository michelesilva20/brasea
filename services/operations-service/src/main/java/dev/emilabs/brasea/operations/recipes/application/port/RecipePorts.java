package dev.emilabs.brasea.operations.recipes.application.port;

import dev.emilabs.brasea.operations.recipes.application.RecipeModels.AuditEntry;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Page;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ProductRef;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeQuery;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeSummary;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionView;
import dev.emilabs.brasea.operations.recipes.domain.Recipe;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.IngredientRef;
import java.time.Instant;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Portas de saída de fichas técnicas. Todas executam dentro da transação aberta pelo caso de
 * uso, depois que o contexto autorizado foi estabelecido. As consultas filtram a organização
 * explicitamente e o RLS repete o filtro no banco.
 */
public final class RecipePorts {

  private RecipePorts() {}

  public interface RecipeStore {
    void insert(Recipe recipe);

    Optional<Recipe> find(UUID organizationId, UUID id);

    /** Bloqueia a linha até o fim da transação (publicação). */
    Optional<Recipe> lock(UUID organizationId, UUID id);

    /** Devolve false quando a versão esperada não confere (outra alteração chegou antes). */
    boolean update(Recipe recipe, long expectedVersion);

    RecipeContent draft(UUID organizationId, UUID recipeId);

    void replaceDraft(UUID organizationId, UUID recipeId, RecipeContent draft);

    void insertVersion(UUID organizationId, UUID recipeId, int number, RecipeContent content, Instant publishedAt,
        UUID publishedBy, String correlationId);

    Optional<RecipeView> view(UUID organizationId, UUID id);

    Page<RecipeListView> list(UUID organizationId, RecipeQuery query);

    Page<VersionListView> versions(UUID organizationId, UUID recipeId, int page, int size);

    Optional<VersionView> version(UUID organizationId, UUID recipeId, int number);

    RecipeSummary summary(UUID organizationId);
  }

  /**
   * Leitura de ingredientes e produtos da mesma organização, no mesmo banco e transação. É
   * consulta de leitura; Recipes nunca grava em Catalog ou Ingredients.
   */
  public interface RecipeReferences {
    Map<UUID, IngredientRef> ingredients(UUID organizationId, Collection<UUID> ids);

    Optional<ProductRef> product(UUID organizationId, UUID id);
  }

  public interface RecipeAuditLog {
    void record(AuditEntry entry);
  }

  public interface RecipeIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID resourceId, Integer resourceNumber) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId,
        Integer resourceNumber, int status);
  }
}
