package dev.emilabs.brasea.operations.ingredients.application.port;

import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.AuditEntry;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientSummary;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Page;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategory;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Portas de saída de ingredientes. Todas executam dentro da transação aberta pelo caso de uso,
 * depois que o contexto autorizado foi estabelecido. As consultas filtram a organização
 * explicitamente e o RLS repete o filtro no banco.
 */
public final class IngredientPorts {

  private IngredientPorts() {}

  public interface IngredientCategoryStore {
    void insert(IngredientCategory category);

    Optional<IngredientCategory> find(UUID organizationId, UUID id);

    /** Devolve false quando a versão esperada não confere (outra alteração chegou antes). */
    boolean update(IngredientCategory category, long expectedVersion);

    long countActiveIngredients(UUID organizationId, UUID categoryId);

    Optional<CategoryView> view(UUID organizationId, UUID id);

    Page<CategoryView> list(UUID organizationId, CategoryQuery query);
  }

  public interface IngredientStore {
    void insert(Ingredient ingredient);

    Optional<Ingredient> find(UUID organizationId, UUID id);

    boolean update(Ingredient ingredient, long expectedVersion);

    Optional<IngredientView> view(UUID organizationId, UUID id);

    Page<IngredientView> list(UUID organizationId, IngredientQuery query);

    IngredientSummary summary(UUID organizationId);
  }

  public interface IngredientAuditLog {
    void record(AuditEntry entry);
  }

  public interface IngredientIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID resourceId) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId, int status);
  }
}
