package dev.emilabs.brasea.operations.ingredients.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.Quantity;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

/** Modelo dimensional sem Spring: unidades, dimensões, conversões exatas e precisão. */
class MeasurementTest {

  @Test
  void everyUnitBelongsToExactlyOneDimensionWithACanonicalUnit() {
    assertThat(MeasurementDimension.MASS.units()).containsExactly(MeasurementUnit.MG, MeasurementUnit.G, MeasurementUnit.KG);
    assertThat(MeasurementDimension.VOLUME.units()).containsExactly(MeasurementUnit.ML, MeasurementUnit.L);
    assertThat(MeasurementDimension.COUNT.units()).containsExactly(MeasurementUnit.UNIT);
    assertThat(MeasurementDimension.MASS.canonicalUnit()).isEqualTo(MeasurementUnit.G);
    assertThat(MeasurementDimension.VOLUME.canonicalUnit()).isEqualTo(MeasurementUnit.ML);
    assertThat(MeasurementDimension.COUNT.canonicalUnit()).isEqualTo(MeasurementUnit.UNIT);
    for (MeasurementDimension dimension : MeasurementDimension.values()) {
      assertThat(dimension.canonicalUnit().factorToCanonical()).isEqualByComparingTo(BigDecimal.ONE);
    }
  }

  @Test
  void conversionsInsideTheSameDimensionAreExact() {
    assertThat(Quantity.parse("1", MeasurementUnit.KG).convertTo(MeasurementUnit.G).plain()).isEqualTo("1000");
    assertThat(Quantity.parse("1", MeasurementUnit.G).convertTo(MeasurementUnit.MG).plain()).isEqualTo("1000");
    assertThat(Quantity.parse("1", MeasurementUnit.L).convertTo(MeasurementUnit.ML).plain()).isEqualTo("1000");
    assertThat(Quantity.parse("1", MeasurementUnit.MG).convertTo(MeasurementUnit.KG).plain()).isEqualTo("0.000001");
    assertThat(Quantity.parse("2.5", MeasurementUnit.KG).convertTo(MeasurementUnit.MG).plain()).isEqualTo("2500000");
    assertThat(Quantity.parse("0.333", MeasurementUnit.L).convertTo(MeasurementUnit.ML).plain()).isEqualTo("333");
    assertThat(Quantity.parse("750", MeasurementUnit.ML).convertTo(MeasurementUnit.L).plain()).isEqualTo("0.75");
    assertThat(Quantity.parse("12", MeasurementUnit.UNIT).convertTo(MeasurementUnit.UNIT).plain()).isEqualTo("12");
    // Ida e volta não perde nada.
    Quantity grams = Quantity.parse("123.456789", MeasurementUnit.G);
    assertThat(grams.convertTo(MeasurementUnit.MG).convertTo(MeasurementUnit.G)).isEqualTo(grams);
    Quantity kilos = Quantity.parse("1.234567", MeasurementUnit.KG);
    assertThat(kilos.convertTo(MeasurementUnit.G).convertTo(MeasurementUnit.MG).convertTo(MeasurementUnit.KG))
        .isEqualTo(kilos);
    assertThat(Quantity.parse("1.5", MeasurementUnit.KG).sameMeasureAs(Quantity.parse("1500", MeasurementUnit.G))).isTrue();
    assertThat(Quantity.parse("1500", MeasurementUnit.ML).toCanonical().unit()).isEqualTo(MeasurementUnit.ML);
  }

  @Test
  void conversionsBetweenDimensionsAreRefused() {
    assertThatThrownBy(() -> Quantity.parse("1", MeasurementUnit.KG).convertTo(MeasurementUnit.L))
        .isInstanceOf(IngredientRuleViolation.class)
        .extracting("code").isEqualTo(IngredientRuleViolation.INCOMPATIBLE_UNIT);
    assertThatThrownBy(() -> Quantity.parse("1", MeasurementUnit.UNIT).convertTo(MeasurementUnit.G))
        .extracting("code").isEqualTo(IngredientRuleViolation.INCOMPATIBLE_UNIT);
    assertThatThrownBy(() -> Quantity.parse("1", MeasurementUnit.ML).convertTo(MeasurementUnit.UNIT))
        .extracting("code").isEqualTo(IngredientRuleViolation.INCOMPATIBLE_UNIT);
    assertThat(Quantity.parse("1000", MeasurementUnit.G).sameMeasureAs(Quantity.parse("1000", MeasurementUnit.ML))).isFalse();
    assertThat(MeasurementUnit.KG.compatibleWith(MeasurementUnit.L)).isFalse();
    assertThat(MeasurementUnit.MG.compatibleWith(MeasurementUnit.KG)).isTrue();
  }

  @Test
  void precisionAndLimitsAreRefusedNeverRounded() {
    assertThatThrownBy(() -> Quantity.parse("1.0000001", MeasurementUnit.G))
        .extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    assertThatThrownBy(() -> new Quantity(new BigDecimal("0.0000001"), MeasurementUnit.G))
        .extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    // 0,000001 mg em kg exigiria 12 casas: recusado em vez de virar zero.
    assertThatThrownBy(() -> Quantity.parse("0.000001", MeasurementUnit.MG).convertTo(MeasurementUnit.KG))
        .extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    // 999.999.999.999 kg em mg excede os 12 dígitos inteiros.
    assertThatThrownBy(() -> Quantity.parse("999999999999", MeasurementUnit.KG).convertTo(MeasurementUnit.MG))
        .extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    assertThatThrownBy(() -> new Quantity(new BigDecimal("1000000000000"), MeasurementUnit.G))
        .extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    assertThat(Quantity.parse("999999999999.999999", MeasurementUnit.G).plain()).isEqualTo("999999999999.999999");
    for (String invalid : new String[] {"-1", "1,5", "1e3", "", " 1", "NaN", "0x10"}) {
      assertThatThrownBy(() -> Quantity.parse(invalid, MeasurementUnit.G)).isInstanceOf(IngredientRuleViolation.class);
    }
    assertThatThrownBy(() -> new Quantity(new BigDecimal("-0.5"), MeasurementUnit.L)).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> new Quantity(null, MeasurementUnit.L)).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> new Quantity(BigDecimal.ONE, null)).isInstanceOf(IngredientRuleViolation.class);
  }

  @Test
  void positivityIsRequiredOnlyWhenTheUseCaseAsks() {
    Quantity zero = Quantity.parse("0", MeasurementUnit.UNIT);
    assertThat(zero.plain()).isEqualTo("0");
    assertThatThrownBy(zero::requirePositive).extracting("code").isEqualTo(IngredientRuleViolation.QUANTITY_INVALID);
    assertThat(Quantity.parse("0.000001", MeasurementUnit.G).requirePositive().plain()).isEqualTo("0.000001");
  }

  @Test
  void normalizationKeepsValueAndEquality() {
    Quantity a = new Quantity(new BigDecimal("1.500000"), MeasurementUnit.KG);
    Quantity b = new Quantity(new BigDecimal("1.5"), MeasurementUnit.KG);
    assertThat(a).isEqualTo(b).hasSameHashCodeAs(b);
    assertThat(a.plain()).isEqualTo("1.5");
    assertThat(new Quantity(new BigDecimal("1E+3"), MeasurementUnit.G).plain()).isEqualTo("1000");
    assertThat(Quantity.parse("1", MeasurementUnit.KG)).isNotEqualTo(Quantity.parse("1000", MeasurementUnit.G));
  }

  @Test
  void unknownUnitsAndDimensionsAreRejected() {
    for (String unit : new String[] {"kg", "OZ", "LB", "CX", "PACOTE", "", "UNITS"}) {
      assertThatThrownBy(() -> MeasurementUnit.parse(unit)).isInstanceOf(IngredientRuleViolation.class);
    }
    assertThatThrownBy(() -> MeasurementUnit.parse(null)).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> MeasurementDimension.parse("WEIGHT")).isInstanceOf(IngredientRuleViolation.class);
    assertThat(MeasurementUnit.parse("KG")).isEqualTo(MeasurementUnit.KG);
    assertThat(MeasurementDimension.parse("COUNT")).isEqualTo(MeasurementDimension.COUNT);
  }
}
