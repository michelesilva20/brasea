package dev.emilabs.brasea.operations.costing.domain;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.regex.Pattern;

/**
 * Custo informado de um ingrediente: {@code amount} em BRL comprou {@code quantity}. Nada é
 * arredondado na entrada: casas a mais são recusadas. Zero é um custo válido (água).
 */
public record ReferenceCost(
    BigDecimal amount, BigDecimal quantity, MeasurementUnit unit, BigDecimal canonicalQuantity) {

  public static final String CURRENCY = "BRL";
  private static final int QUANTITY_SCALE = 6;
  private static final Pattern AMOUNT = Pattern.compile("\\d{1,6}(\\.\\d{1,2})?");
  private static final Pattern QUANTITY = Pattern.compile("\\d{1,12}(\\.\\d{1,6})?");

  public static ReferenceCost parse(
      String amount, String currency, String quantity, String unit, MeasurementDimension dimension) {
    if (amount == null || !AMOUNT.matcher(amount).matches()) {
      throw CostRuleViolation.amount("O valor precisa ser um decimal com ponto, de 0 a 999999.99, com até duas casas.");
    }
    if (!CURRENCY.equals(currency)) {
      throw CostRuleViolation.validation("A moeda do custo precisa ser BRL.");
    }
    if (quantity == null || !QUANTITY.matcher(quantity).matches()) {
      throw CostRuleViolation.quantity("A quantidade precisa ser um decimal com ponto, até 12 dígitos inteiros e 6 casas.");
    }
    MeasurementUnit measure = unit(unit);
    if (measure.dimension() != dimension) {
      throw CostRuleViolation.incompatibleUnit();
    }
    BigDecimal bought = normalize(new BigDecimal(quantity));
    if (bought.signum() == 0) {
      throw CostRuleViolation.quantity("A quantidade precisa ser maior que zero.");
    }
    BigDecimal canonical = normalize(bought.multiply(measure.factorToCanonical()));
    if (canonical.scale() > QUANTITY_SCALE) {
      throw CostRuleViolation.quantity(
          "Convertida para " + dimension.canonicalUnit().name() + ", a quantidade passaria de 6 casas decimais.");
    }
    if (dimension == MeasurementDimension.COUNT && canonical.scale() > 0) {
      throw CostRuleViolation.quantity("Ingredientes contados em unidades aceitam só números inteiros.");
    }
    return new ReferenceCost(new BigDecimal(amount).setScale(2, RoundingMode.UNNECESSARY), bought, measure, canonical);
  }

  /** Custo exato de uma quantidade na unidade canônica da mesma dimensão. */
  public ExactAmount costOf(BigDecimal canonical) {
    return new ExactAmount(amount.multiply(canonical), canonicalQuantity);
  }

  public static BigDecimal normalize(BigDecimal value) {
    BigDecimal stripped = value.stripTrailingZeros();
    return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
  }

  private static MeasurementUnit unit(String value) {
    for (MeasurementUnit unit : MeasurementUnit.values()) {
      if (unit.name().equals(value)) {
        return unit;
      }
    }
    throw CostRuleViolation.validation("Unidade de medida inválida. Use MG, G, KG, ML, L ou UNIT.");
  }
}
