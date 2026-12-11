package dev.emilabs.brasea.operations.costing.application.usecase;

import dev.emilabs.brasea.operations.costing.application.CostAccess;
import dev.emilabs.brasea.operations.costing.application.CostFailure;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostRequest;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostSummary;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.MenuItemCostHead;
import dev.emilabs.brasea.operations.costing.application.CostModels.MenuItemCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.Page;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeContentKind;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeHead;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.IngredientCostStore;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.MenuCostReader;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.RecipeCostReader;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Consultas de custo. Todas exigem costs.read; o custo da ficha é calculado aqui, na leitura. */
@Component
public class QueryCosts {

  private final CostAccess access;
  private final IngredientCostStore costs;
  private final RecipeCostReader recipes;
  private final MenuCostReader menu;

  public QueryCosts(CostAccess access, IngredientCostStore costs, RecipeCostReader recipes, MenuCostReader menu) {
    this.access = access;
    this.costs = costs;
    this.recipes = recipes;
    this.menu = menu;
  }

  public Page<IngredientCostView> ingredients(CostRequest request, IngredientCostQuery query) {
    return access.read(request, tenant -> costs.list(tenant.organizationId(), query));
  }

  public CostSummary summary(CostRequest request) {
    return access.read(request, tenant -> costs.summary(tenant.organizationId()));
  }

  public Page<CostEntry> entries(CostRequest request, UUID ingredientId, int page, int size) {
    return access.read(request, tenant -> {
      costs.ingredient(tenant.organizationId(), ingredientId).orElseThrow(CostFailure::ingredientNotFound);
      return costs.entries(tenant.organizationId(), ingredientId, page, size);
    });
  }

  public Page<RecipeCostView> recipes(CostRequest request, RecipeCostQuery query) {
    return access.read(request, tenant -> {
      Page<RecipeHead> heads = recipes.published(tenant.organizationId(), query);
      var items = recipes.items(tenant.organizationId(), heads.items().stream().map(RecipeHead::id).toList(),
          RecipeContentKind.PUBLISHED);
      List<RecipeCostView> views = heads.items().stream()
          .map(head -> RecipeCostView.of(head, items.getOrDefault(head.id(), List.of())))
          .toList();
      return new Page<>(views, heads.page(), heads.size(), heads.totalElements());
    });
  }

  public RecipeCostView recipe(CostRequest request, UUID recipeId, RecipeContentKind content) {
    return access.read(request, tenant -> {
      if (!recipes.exists(tenant.organizationId(), recipeId)) {
        throw CostFailure.recipeNotFound();
      }
      RecipeHead head = recipes.head(tenant.organizationId(), recipeId, content)
          .orElseThrow(CostFailure::recipeVersionNotFound);
      var items = recipes.items(tenant.organizationId(), List.of(recipeId), content);
      return RecipeCostView.of(head, items.getOrDefault(recipeId, List.of()));
    });
  }

  /** Custo dos itens do cardápio da unidade (P7 da ENG-019), na ordem do cardápio. Exige a unidade. */
  public List<MenuItemCostView> menuItems(CostRequest request) {
    if (request.unitId() == null) {
      throw CostFailure.unitRequired();
    }
    return access.read(request, tenant -> {
      List<MenuItemCostHead> heads = menu.menuItems(tenant.organizationId(), tenant.unitId());
      List<UUID> recipeIds = heads.stream().map(MenuItemCostHead::recipeId).filter(Objects::nonNull).distinct().toList();
      var items = recipes.items(tenant.organizationId(), recipeIds, RecipeContentKind.PUBLISHED);
      return heads.stream()
          .map(head -> MenuItemCostView.of(head, head.recipeId() == null ? List.of()
              : items.getOrDefault(head.recipeId(), List.of())))
          .toList();
    });
  }
}
