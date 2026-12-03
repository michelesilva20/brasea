package dev.emilabs.brasea.operations.ingredients.domain.measurement;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.util.Arrays;
import java.util.List;

/**
 * Grandeza física de uma unidade. Proposta técnica ENG-015 (sem requisito oficial recuperado):
 * massa, volume e contagem. Não há conversão entre dimensões: converter massa em volume exige
 * densidade homologada; converter contagem em massa exige fator específico do ingrediente.
 */
public enum MeasurementDimension {
  MASS,
  VOLUME,
  COUNT;

  /** Unidade canônica da dimensão (fator 1): G, ML e UNIT. */
  public MeasurementUnit canonicalUnit() {
    return switch (this) {
      case MASS -> MeasurementUnit.G;
      case VOLUME -> MeasurementUnit.ML;
      case COUNT -> MeasurementUnit.UNIT;
    };
  }

  public List<MeasurementUnit> units() {
    return Arrays.stream(MeasurementUnit.values()).filter(unit -> unit.dimension() == this).toList();
  }

  public static MeasurementDimension parse(String value) {
    if (value != null) {
      for (MeasurementDimension dimension : values()) {
        if (dimension.name().equals(value)) {
          return dimension;
        }
      }
    }
    throw IngredientRuleViolation.ingredient("Dimensão de medida inválida. Use MASS, VOLUME ou COUNT.");
  }
}
