package dev.emilabs.brasea.operations.costing.domain;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Valor monetário como fração exata. Dividir o preço pela quantidade comprada gera dízimas
 * (R$ 10,00 por 3 kg); somar valores já arredondados acumularia erro. Aqui nada é arredondado
 * até {@link #rounded(int)}, chamado só para apresentar.
 */
public record ExactAmount(BigDecimal numerator, BigDecimal denominator) {

  public static final ExactAmount ZERO = new ExactAmount(BigDecimal.ZERO, BigDecimal.ONE);

  public ExactAmount {
    if (numerator == null || denominator == null || denominator.signum() <= 0) {
      throw new IllegalArgumentException("Fração de custo inválida.");
    }
  }

  public static ExactAmount of(BigDecimal value) {
    return new ExactAmount(value, BigDecimal.ONE);
  }

  public ExactAmount plus(ExactAmount other) {
    return new ExactAmount(
        numerator.multiply(other.denominator).add(other.numerator.multiply(denominator)),
        denominator.multiply(other.denominator));
  }

  public ExactAmount minus(ExactAmount other) {
    return plus(new ExactAmount(other.numerator.negate(), other.denominator));
  }

  public ExactAmount times(BigDecimal factor) {
    return new ExactAmount(numerator.multiply(factor), denominator);
  }

  public ExactAmount dividedBy(BigDecimal divisor) {
    return new ExactAmount(numerator, denominator.multiply(divisor));
  }

  /** Arredondamento único, meio para cima (HALF_UP), na escala pedida. */
  public BigDecimal rounded(int scale) {
    return numerator.divide(denominator, scale, RoundingMode.HALF_UP);
  }
}
