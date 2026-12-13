package dev.emilabs.brasea.operations.recipes.domain;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Quantidades exatas das fichas. {@link BigDecimal}, nunca float ou double; nada é arredondado:
 * o que excede a precisão é recusado. Usa as unidades e os fatores da interface pública
 * {@code measurement} de Ingredients, sem duplicá-los.
 */
public final class RecipeQuantities {

  public static final int SCALE = 6;
  private static final Pattern DECIMAL = Pattern.compile("\\d{1,12}(\\.\\d{1,6})?");

  private RecipeQuantities() {}

  /** Lê o texto decimal com ponto ("1.250"). Sem sinal, vírgula ou notação científica. */
  public static BigDecimal parse(String value, String field) {
    if (value == null || !DECIMAL.matcher(value).matches()) {
      throw RecipeRuleViolation.quantity(
          field + " precisa ser um decimal com ponto, até 12 dígitos inteiros e 6 casas.");
    }
    return normalize(new BigDecimal(value));
  }

  public static MeasurementUnit unit(String value) {
    if (value != null) {
      for (MeasurementUnit unit : MeasurementUnit.values()) {
        if (unit.name().equals(value)) {
          return unit;
        }
      }
    }
    throw RecipeRuleViolation.validation("Unidade de medida inválida. Use MG, G, KG, ML, L ou UNIT.");
  }

  /**
   * Converte para a unidade canônica da dimensão do ingrediente. A multiplicação por potência
   * de dez é exata; resultado com mais de 6 casas é recusado. COUNT só aceita inteiros.
   */
  public static BigDecimal canonical(BigDecimal amount, MeasurementUnit unit, MeasurementDimension dimension) {
    if (unit.dimension() != dimension) {
      throw RecipeRuleViolation.incompatibleUnit(
          "A unidade " + unit.name() + " não pertence à dimensão " + dimension.name() + " do ingrediente.");
    }
    if (amount.signum() <= 0) {
      throw RecipeRuleViolation.quantity("A quantidade de cada ingrediente precisa ser maior que zero.");
    }
    BigDecimal canonical = normalize(amount.multiply(unit.factorToCanonical()));
    if (canonical.scale() > SCALE) {
      throw RecipeRuleViolation.quantity(
          "Convertida para " + dimension.canonicalUnit().name() + ", a quantidade passaria de 6 casas decimais.");
    }
    if (dimension == MeasurementDimension.COUNT && canonical.scale() > 0) {
      throw RecipeRuleViolation.quantity("Ingredientes contados em unidades aceitam só números inteiros.");
    }
    return canonical;
  }

  /** Remove zeros à direita sem notação científica (escala nunca negativa). */
  public static BigDecimal normalize(BigDecimal value) {
    BigDecimal stripped = value.stripTrailingZeros();
    return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
  }
}
