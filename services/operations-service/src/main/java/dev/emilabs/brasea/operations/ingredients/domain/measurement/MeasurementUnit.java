package dev.emilabs.brasea.operations.ingredients.domain.measurement;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.math.BigDecimal;

/**
 * Unidades autorizadas nesta versão, cada uma com o fator exato (decimal, nunca binário) até a
 * unidade canônica da sua dimensão. 1 KG = 1000 G; 1 G = 1000 MG; 1 L = 1000 ML.
 * Caixas, pacotes, garrafas e porções não são unidades universais: dependem de cada
 * apresentação de compra e ficam para quando houver requisito homologado.
 */
public enum MeasurementUnit {
  MG(MeasurementDimension.MASS, "0.001"),
  G(MeasurementDimension.MASS, "1"),
  KG(MeasurementDimension.MASS, "1000"),
  ML(MeasurementDimension.VOLUME, "1"),
  L(MeasurementDimension.VOLUME, "1000"),
  UNIT(MeasurementDimension.COUNT, "1");

  private final MeasurementDimension dimension;
  private final BigDecimal factorToCanonical;

  MeasurementUnit(MeasurementDimension dimension, String factorToCanonical) {
    this.dimension = dimension;
    this.factorToCanonical = new BigDecimal(factorToCanonical);
  }

  public MeasurementDimension dimension() {
    return dimension;
  }

  /** Quantas unidades canônicas cabem em uma desta unidade. Exato. */
  public BigDecimal factorToCanonical() {
    return factorToCanonical;
  }

  public boolean compatibleWith(MeasurementUnit other) {
    return other != null && other.dimension == dimension;
  }

  public static MeasurementUnit parse(String value) {
    if (value != null) {
      for (MeasurementUnit unit : values()) {
        if (unit.name().equals(value)) {
          return unit;
        }
      }
    }
    throw IngredientRuleViolation.ingredient("Unidade de medida inválida. Use MG, G, KG, ML, L ou UNIT.");
  }
}
