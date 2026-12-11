package dev.emilabs.brasea.operations.costing.application;

import dev.emilabs.brasea.operations.costing.domain.CostSheet;
import dev.emilabs.brasea.operations.costing.domain.ExactAmount;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Modelos de leitura e consulta de custo. Separados dos DTOs HTTP. */
public final class CostModels {

  private CostModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record CostRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  /** Ingrediente como Costing o enxerga. */
  public record IngredientRef(UUID id, MeasurementDimension dimension, boolean archived) {}

  public record CostEntry(UUID ingredientId, int number, ReferenceCost cost, Instant recordedAt, UUID recordedBy) {}

  public record IngredientCostView(
      UUID ingredientId, String name, String code, boolean archived, MeasurementDimension dimension,
      MeasurementUnit baseUnit, CostEntry current) {

    /** Custo exato de uma unidade base; nulo sem custo. */
    public ExactAmount costPerBaseUnit() {
      return current == null ? null : current.cost().costOf(baseUnit.factorToCanonical());
    }
  }

  public record CostSummary(
      long activeIngredients, long withCost, long withoutCost, long publishedRecipes, long completeRecipes,
      long incompleteRecipes) {}

  /** Cabeçalho de uma ficha e do conteúdo a custear. versionNumber nulo = rascunho. */
  public record RecipeHead(
      UUID id, String name, boolean archived, Integer versionNumber, UUID productId, String productName,
      BigDecimal productPrice, BigDecimal yieldQuantity, String yieldUnit) {

    public boolean soldByYieldUnit() {
      return "PORTION".equals(yieldUnit) || "UNIT".equals(yieldUnit);
    }
  }

  public record RecipeItem(
      UUID ingredientId, String ingredientName, boolean ingredientArchived, BigDecimal quantity, MeasurementUnit unit,
      BigDecimal canonicalQuantity, CostEntry reference) {

    public ExactAmount cost() {
      return reference == null ? null : reference.cost().costOf(canonicalQuantity);
    }
  }

  public record RecipeCostView(RecipeHead recipe, CostSheet sheet, List<RecipeItem> items) {

    public static RecipeCostView of(RecipeHead head, List<RecipeItem> items) {
      // Stream.toList aceita nulo: item sem custo continua contado.
      List<ExactAmount> costs = items.stream().map(RecipeItem::cost).toList();
      return new RecipeCostView(
          head, CostSheet.of(costs, head.yieldQuantity(), head.soldByYieldUnit(), head.productPrice()), items);
    }
  }

  /**
   * Item visível do cardápio da unidade com a ficha ativa e publicada do produto (ENG-019).
   * recipeId nulo = sem ficha. effectivePrice = preço da unidade ou do catálogo.
   */
  public record MenuItemCostHead(
      UUID menuItemId, UUID productId, String productName, BigDecimal effectivePrice, UUID recipeId,
      BigDecimal yieldQuantity, String yieldUnit) {

    public boolean soldByYieldUnit() {
      return "PORTION".equals(yieldUnit) || "UNIT".equals(yieldUnit);
    }
  }

  public enum MenuItemCostStatus { COMPLETE, INCOMPLETE, NO_RECIPE, NOT_PORTIONED }

  /** Custo por porção e comparação com o preço efetivo (P7). Valores só com status COMPLETE. */
  public record MenuItemCostView(MenuItemCostHead item, MenuItemCostStatus status, int missingItems, CostSheet sheet) {

    public static MenuItemCostView of(MenuItemCostHead head, List<RecipeItem> items) {
      if (head.recipeId() == null) {
        return new MenuItemCostView(head, MenuItemCostStatus.NO_RECIPE, 0, null);
      }
      List<ExactAmount> costs = items.stream().map(RecipeItem::cost).toList();
      CostSheet sheet = CostSheet.of(costs, head.yieldQuantity(), head.soldByYieldUnit(), head.effectivePrice());
      if (sheet.coverage() != CostSheet.Coverage.COMPLETE) {
        return new MenuItemCostView(head, MenuItemCostStatus.INCOMPLETE, sheet.missingItems(), null);
      }
      if (!head.soldByYieldUnit()) {
        return new MenuItemCostView(head, MenuItemCostStatus.NOT_PORTIONED, 0, null);
      }
      return new MenuItemCostView(head, MenuItemCostStatus.COMPLETE, 0, sheet);
    }
  }

  public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long totalPages() {
      return totalElements == 0 ? 0 : (totalElements + size - 1) / size;
    }
  }

  public record Recorded(CostEntry entry, boolean replayed) {}

  public enum IngredientSort { NAME, RECORDED_AT }

  /** archived nulo = todos; withCost nulo = com ou sem custo. */
  public record IngredientCostQuery(
      int page, int size, String search, Boolean archived, Boolean withCost, IngredientSort sort, boolean descending) {}

  /** complete nulo = qualquer cobertura. */
  public record RecipeCostQuery(int page, int size, String search, Boolean complete, boolean descending) {}

  public enum RecipeContentKind { PUBLISHED, DRAFT }
}
