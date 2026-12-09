package dev.emilabs.brasea.operations.inventory.domain;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import java.util.regex.Pattern;

/**
 * Regras puras do livro de estoque. Toda quantidade é {@link BigDecimal}, nunca float ou
 * double, e nada é arredondado: o que excede a precisão é recusado.
 * <ul>
 *   <li>entrada: até 12 dígitos inteiros e 6 decimais, numa unidade da dimensão do ingrediente;</li>
 *   <li>o saldo fica na unidade canônica (G, ML, UNIT); a conversão por fator exato não pode
 *       passar de 6 decimais (por exemplo 0,0001 MG é recusado);</li>
 *   <li>ingredientes de contagem aceitam só inteiros (decisão 8 da ENG-016);</li>
 *   <li>o saldo nunca fica negativo nem passa de 15 dígitos inteiros.</li>
 * </ul>
 */
public final class StockLedger {

  public static final int SCALE = 6;
  public static final BigDecimal MAX_BALANCE = new BigDecimal("999999999999999.999999");
  public static final int MAX_REASON = 280;
  public static final int MIN_REQUIRED_REASON = 3;
  private static final Pattern DECIMAL = Pattern.compile("\\d{1,12}(\\.\\d{1,6})?");

  /** Efeito de uma movimentação: diferença e saldo resultante, ambos na unidade canônica. */
  public record Entry(BigDecimal delta, BigDecimal balanceAfter) {}

  private StockLedger() {}

  public static MeasurementUnit unit(String value) {
    if (value != null) {
      for (MeasurementUnit unit : MeasurementUnit.values()) {
        if (unit.name().equals(value)) {
          return unit;
        }
      }
    }
    throw InventoryRuleViolation.validation("Unidade de medida inválida. Use MG, G, KG, ML, L ou UNIT.");
  }

  /** Quantidade informada, validada como texto decimal. */
  public static BigDecimal quantity(String value) {
    if (value == null || !DECIMAL.matcher(value).matches()) {
      throw InventoryRuleViolation.quantity("A quantidade precisa ser um decimal com ponto, até 12 dígitos inteiros e 6 casas.");
    }
    return new BigDecimal(value);
  }

  /**
   * Converte a quantidade informada para a unidade canônica da dimensão do ingrediente. A
   * divisão é exata (fatores são potências de dez); resultado com mais de 6 decimais é recusado.
   */
  public static BigDecimal canonical(BigDecimal amount, MeasurementUnit unit, MeasurementDimension dimension) {
    if (unit.dimension() != dimension) {
      throw InventoryRuleViolation.incompatibleUnit(
          "A unidade " + unit.name() + " não pertence à dimensão " + dimension.name() + " do ingrediente.");
    }
    BigDecimal canonical = normalize(amount.multiply(unit.factorToCanonical()));
    if (canonical.scale() > SCALE) {
      throw InventoryRuleViolation.quantity(
          "Convertida para " + dimension.canonicalUnit().name() + ", a quantidade passaria de 6 casas decimais.");
    }
    if (dimension == MeasurementDimension.COUNT && canonical.scale() > 0) {
      throw InventoryRuleViolation.quantity("Ingredientes contados em unidades aceitam só números inteiros.");
    }
    return canonical;
  }

  /** Calcula o efeito de uma movimentação sobre o saldo atual, já bloqueado. */
  public static Entry record(MovementType type, BigDecimal onHand, BigDecimal canonicalQuantity) {
    requireNonNegative(onHand);
    if (canonicalQuantity.signum() < 0) {
      throw InventoryRuleViolation.quantity("A quantidade não pode ser negativa.");
    }
    BigDecimal delta = switch (type.effect()) {
      case INFLOW -> positive(canonicalQuantity);
      case OUTFLOW -> positive(canonicalQuantity).negate();
      case SET -> canonicalQuantity.subtract(onHand);
      case OPPOSITE -> throw InventoryRuleViolation.validation("O estorno só é registrado pela rota de estorno.");
    };
    return apply(onHand, delta);
  }

  /** Estorno: efeito oposto ao da movimentação original, sobre o saldo atual. */
  public static Entry reverse(MovementType originalType, BigDecimal originalDelta, BigDecimal onHand) {
    requireNonNegative(onHand);
    if (originalType == MovementType.REVERSAL) {
      throw InventoryRuleViolation.notReversible("Um estorno não pode ser estornado.");
    }
    if (originalDelta.signum() == 0) {
      throw InventoryRuleViolation.notReversible("Esta contagem não alterou o saldo; não há o que estornar.");
    }
    return apply(onHand, originalDelta.negate());
  }

  /** Ingrediente arquivado aceita saídas, perda, contagem e estorno; recusa entrada (decisão 7). */
  public static void requireAccepts(MovementType type, boolean ingredientArchived) {
    if (ingredientArchived && type.inflow()) {
      throw InventoryRuleViolation.ingredientArchived();
    }
  }

  /** Motivo normalizado: obrigatório em ajustes, perda e estorno. */
  public static String reason(MovementType type, String raw) {
    String value = raw == null ? null : raw.strip();
    if (value != null && value.isEmpty()) {
      value = null;
    }
    if (value == null) {
      if (type.requiresReason()) {
        throw InventoryRuleViolation.validation("Informe o motivo desta movimentação.");
      }
      return null;
    }
    if (value.codePoints().anyMatch(Character::isISOControl)) {
      throw InventoryRuleViolation.validation("O motivo não aceita caracteres de controle.");
    }
    if (value.length() > MAX_REASON) {
      throw InventoryRuleViolation.validation("O motivo aceita até " + MAX_REASON + " caracteres.");
    }
    if (type.requiresReason() && value.length() < MIN_REQUIRED_REASON) {
      throw InventoryRuleViolation.validation("Descreva o motivo com pelo menos " + MIN_REQUIRED_REASON + " caracteres.");
    }
    return value;
  }

  private static Entry apply(BigDecimal onHand, BigDecimal delta) {
    BigDecimal after = onHand.add(delta);
    if (after.signum() < 0) {
      throw InventoryRuleViolation.insufficientStock();
    }
    if (after.compareTo(MAX_BALANCE) > 0) {
      throw InventoryRuleViolation.quantity("O saldo resultante excede o limite permitido.");
    }
    return new Entry(normalize(delta), normalize(after));
  }

  private static BigDecimal positive(BigDecimal quantity) {
    if (quantity.signum() == 0) {
      throw InventoryRuleViolation.quantity("A quantidade precisa ser maior que zero.");
    }
    return quantity;
  }

  private static void requireNonNegative(BigDecimal onHand) {
    if (onHand == null || onHand.signum() < 0) {
      throw new IllegalStateException("Saldo inválido no livro de estoque.");
    }
  }

  /** Remove zeros à direita sem notação científica (escala nunca negativa). */
  public static BigDecimal normalize(BigDecimal value) {
    BigDecimal stripped = value.stripTrailingZeros();
    return stripped.scale() < 0 ? stripped.setScale(0) : stripped;
  }

  /** Converte do canônico para outra unidade da mesma dimensão, só para exibição (até 9 casas). */
  public static BigDecimal display(BigDecimal canonical, MeasurementUnit target) {
    return normalize(canonical.divide(target.factorToCanonical()));
  }
}
