package dev.emilabs.brasea.operations.ingredients.domain.measurement;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * Quantidade exata em uma unidade autorizada. Fundação para Inventory (ENG-016) e Recipes
 * (ENG-017); esta missão não grava quantidades. Proposta técnica:
 * <ul>
 *   <li>{@link BigDecimal}; nunca float ou double;</li>
 *   <li>não negativa; casos de uso que exigem valor positivo chamam {@link #requirePositive()};</li>
 *   <li>até 6 casas decimais e até 12 dígitos inteiros; mais casas são recusadas, nunca arredondadas;</li>
 *   <li>conversão somente dentro da mesma dimensão, por fatores exatos; um resultado que exceda
 *       a precisão é recusado em vez de arredondado.</li>
 * </ul>
 */
public record Quantity(BigDecimal amount, MeasurementUnit unit) {

  public static final int MAX_SCALE = 6;
  public static final int MAX_INTEGER_DIGITS = 12;
  private static final Pattern DECIMAL = Pattern.compile("\\d{1,12}(\\.\\d{1,6})?");

  public Quantity {
    if (amount == null || unit == null) {
      throw IngredientRuleViolation.quantity("Informe a quantidade e a unidade.");
    }
    if (amount.signum() < 0) {
      throw IngredientRuleViolation.quantity("A quantidade não pode ser negativa.");
    }
    BigDecimal normalized = amount.stripTrailingZeros();
    if (normalized.scale() < 0) {
      normalized = normalized.setScale(0);
    }
    if (normalized.scale() > MAX_SCALE) {
      throw IngredientRuleViolation.quantity("A quantidade aceita no máximo " + MAX_SCALE + " casas decimais.");
    }
    if (normalized.precision() - normalized.scale() > MAX_INTEGER_DIGITS) {
      throw IngredientRuleViolation.quantity("A quantidade excede o limite permitido.");
    }
    amount = normalized;
  }

  /** Lê o formato textual ("1.250"). Sem sinal, vírgula ou notação científica. */
  public static Quantity parse(String amount, MeasurementUnit unit) {
    if (amount == null || !DECIMAL.matcher(amount).matches()) {
      throw IngredientRuleViolation.quantity("A quantidade precisa ser um decimal com ponto e até seis casas.");
    }
    return new Quantity(new BigDecimal(amount), unit);
  }

  public Quantity requirePositive() {
    if (amount.signum() == 0) {
      throw IngredientRuleViolation.quantity("A quantidade precisa ser maior que zero.");
    }
    return this;
  }

  public MeasurementDimension dimension() {
    return unit.dimension();
  }

  /**
   * Converte para outra unidade da mesma dimensão. Os fatores são potências de dez, então a
   * divisão é sempre exata; se o resultado precisar de mais de seis casas, a conversão é recusada.
   */
  public Quantity convertTo(MeasurementUnit target) {
    if (target == null) {
      throw IngredientRuleViolation.incompatibleUnit("Informe a unidade de destino.");
    }
    if (!unit.compatibleWith(target)) {
      throw IngredientRuleViolation.incompatibleUnit(
          "Não é possível converter " + unit.name() + " (" + unit.dimension().name() + ") em "
              + target.name() + " (" + target.dimension().name() + ").");
    }
    if (target == unit) {
      return this;
    }
    BigDecimal converted = amount.multiply(unit.factorToCanonical()).divide(target.factorToCanonical());
    return new Quantity(converted, target);
  }

  public Quantity toCanonical() {
    return convertTo(unit.dimension().canonicalUnit());
  }

  /** Mesma medida física, em qualquer unidade da mesma dimensão. Dimensões diferentes nunca se igualam. */
  public boolean sameMeasureAs(Quantity other) {
    return other != null
        && unit.compatibleWith(other.unit)
        && toCanonical().amount().compareTo(other.toCanonical().amount()) == 0;
  }

  public String plain() {
    return amount.toPlainString();
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Quantity quantity && unit == quantity.unit && amount.compareTo(quantity.amount) == 0;
  }

  @Override
  public int hashCode() {
    return Objects.hash(amount, unit);
  }
}
