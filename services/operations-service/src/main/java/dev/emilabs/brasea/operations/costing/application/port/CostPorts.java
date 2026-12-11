package dev.emilabs.brasea.operations.costing.application.port;

import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostSummary;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientRef;
import dev.emilabs.brasea.operations.costing.application.CostModels.MenuItemCostHead;
import dev.emilabs.brasea.operations.costing.application.CostModels.Page;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeContentKind;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeHead;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeItem;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Portas de saída de custo. Executam dentro da transação aberta pelo caso de uso, com o
 * contexto autorizado já estabelecido; filtram a organização e o RLS repete o filtro.
 */
public final class CostPorts {

  private CostPorts() {}

  public interface IngredientCostStore {
    Optional<IngredientRef> ingredient(UUID organizationId, UUID ingredientId);

    /** Grava a próxima entrada do ingrediente e devolve como ficou no livro. */
    CostEntry append(UUID organizationId, UUID ingredientId, ReferenceCost cost, Instant recordedAt, UUID recordedBy,
        String correlationId);

    Optional<CostEntry> entry(UUID organizationId, UUID ingredientId, int number);

    Page<CostEntry> entries(UUID organizationId, UUID ingredientId, int page, int size);

    Page<IngredientCostView> list(UUID organizationId, IngredientCostQuery query);

    CostSummary summary(UUID organizationId);
  }

  /** Fichas e itens lidos no mesmo banco e transação. Costing nunca grava em Recipes. */
  public interface RecipeCostReader {
    boolean exists(UUID organizationId, UUID recipeId);

    /** Fichas ativas com versão publicada. */
    Page<RecipeHead> published(UUID organizationId, RecipeCostQuery query);

    /** Vazio quando se pede a versão publicada de uma ficha que ainda não tem uma. */
    Optional<RecipeHead> head(UUID organizationId, UUID recipeId, RecipeContentKind content);

    Map<UUID, List<RecipeItem>> items(UUID organizationId, Collection<UUID> recipeIds, RecipeContentKind content);
  }

  /** Cardápio visível da unidade, lido no mesmo banco e transação. Costing nunca grava no cardápio. */
  public interface MenuCostReader {
    List<MenuItemCostHead> menuItems(UUID organizationId, UUID unitId);
  }

  public interface CostIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID ingredientId, int number) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID ingredientId, int number);
  }
}
