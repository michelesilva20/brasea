package dev.emilabs.brasea.operations.costing.domain;

import java.math.BigDecimal;
import java.util.List;

/**
 * Custo de uma ficha a partir dos seus itens. Com qualquer item sem custo a ficha é
 * INCOMPLETE e não tem total, custo por rendimento nem comparação, e nenhum valor parcial é exposto.
 */
public record CostSheet(
    Coverage coverage, int missingItems, ExactAmount total, ExactAmount perYieldUnit, PriceComparison comparison) {

  public enum Coverage { COMPLETE, INCOMPLETE, EMPTY }

  /** Uma venda do produto equivale a uma porção ou unidade do rendimento (C8). */
  public record PriceComparison(BigDecimal price, ExactAmount costPercent, ExactAmount grossMargin) {}

  /**
   * @param itemCosts custo exato de cada item; nulo quando o ingrediente não tem custo
   * @param yieldQuantity rendimento; nulo em rascunho sem rendimento
   * @param soldByYieldUnit verdadeiro quando o rendimento é em porções ou unidades
   * @param price preço base do produto vinculado; nulo sem produto
   */
  public static CostSheet of(
      List<ExactAmount> itemCosts, BigDecimal yieldQuantity, boolean soldByYieldUnit, BigDecimal price) {
    ExactAmount sum = ExactAmount.ZERO;
    int missing = 0;
    for (ExactAmount cost : itemCosts) {
      if (cost == null) {
        missing++;
      } else {
        sum = sum.plus(cost);
      }
    }
    if (itemCosts.isEmpty() || missing > 0) {
      return new CostSheet(itemCosts.isEmpty() ? Coverage.EMPTY : Coverage.INCOMPLETE, missing, null, null, null);
    }
    ExactAmount perUnit = yieldQuantity == null ? null : sum.dividedBy(yieldQuantity);
    PriceComparison comparison = null;
    if (perUnit != null && soldByYieldUnit && price != null && price.signum() > 0) {
      comparison = new PriceComparison(
          price, perUnit.times(BigDecimal.valueOf(100)).dividedBy(price), ExactAmount.of(price).minus(perUnit));
    }
    return new CostSheet(Coverage.COMPLETE, 0, sum, perUnit, comparison);
  }
}
