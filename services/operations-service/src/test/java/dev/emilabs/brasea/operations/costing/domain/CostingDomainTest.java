package dev.emilabs.brasea.operations.costing.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import dev.emilabs.brasea.operations.costing.domain.CostSheet.Coverage;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class CostingDomainTest {

  @Test
  void acceptsAmountsFromZeroWithTwoDecimalsAndConvertsExactly() {
    ReferenceCost flour = mass("28.9", "5", "KG");
    assertThat(flour.amount().toPlainString()).isEqualTo("28.90");
    assertThat(flour.canonicalQuantity()).isEqualByComparingTo("5000");
    assertThat(flour.costOf(d("500")).rounded(2)).isEqualTo(d("2.89"));
    assertThat(mass("0", "1", "KG").costOf(d("10")).rounded(2)).isEqualTo(d("0.00"));
    assertThat(mass("999999.99", "1", "G").amount()).isEqualTo(d("999999.99"));
    assertThat(mass("1", "500", "MG").canonicalQuantity()).isEqualByComparingTo("0.5");
  }

  @Test
  void refusesInvalidAmountsInsteadOfRounding() {
    for (String amount : new String[] {null, "", "-1", "1.999", "1,50", "1e3", "1000000", " 1", "R$ 1"}) {
      assertThat(code(() -> mass(amount, "1", "KG"))).as("" + amount).isEqualTo("INVALID_AMOUNT");
    }
    assertThat(code(() -> ReferenceCost.parse("1", "USD", "1", "KG", MeasurementDimension.MASS)))
        .isEqualTo("COST_VALIDATION_FAILED");
  }

  @Test
  void refusesInvalidQuantitiesAndUnits() {
    for (String quantity : new String[] {null, "0", "0.000000", "-1", "1,5", "1.0000001"}) {
      assertThat(code(() -> mass("1", quantity, "KG"))).as("" + quantity).isEqualTo("INVALID_QUANTITY");
    }
    assertThat(code(() -> mass("1", "0.0001", "MG"))).isEqualTo("INVALID_QUANTITY");
    assertThat(code(() -> mass("1", "1", "L"))).isEqualTo("INCOMPATIBLE_UNIT");
    assertThat(code(() -> mass("1", "1", "LB"))).isEqualTo("COST_VALIDATION_FAILED");
    assertThat(code(() -> ReferenceCost.parse("1", "BRL", "1.5", "UNIT", MeasurementDimension.COUNT)))
        .isEqualTo("INVALID_QUANTITY");
  }

  @Test
  void sumsExactFractionsAndRoundsOnlyOnce() {
    // R$ 10,00 por 3 kg: três itens de 1 kg somam exatamente R$ 10,00, não 9,99.
    ExactAmount third = mass("10", "3", "KG").costOf(d("1000"));
    assertThat(third.rounded(6)).isEqualTo(d("3.333333"));
    CostSheet sheet = CostSheet.of(List.of(third, third, third), d("4"), true, d("5.00"));
    assertThat(sheet.coverage()).isEqualTo(Coverage.COMPLETE);
    assertThat(sheet.total().rounded(2)).isEqualTo(d("10.00"));
    assertThat(sheet.perYieldUnit().rounded(6)).isEqualTo(d("2.500000"));
    assertThat(sheet.comparison().costPercent().rounded(2)).isEqualTo(d("50.00"));
    assertThat(sheet.comparison().grossMargin().rounded(2)).isEqualTo(d("2.50"));
    assertThat(ExactAmount.of(d("0.005")).rounded(2)).isEqualTo(d("0.01"));
  }

  @Test
  void costAboveThePriceGivesANegativeMargin() {
    CostSheet sheet = CostSheet.of(List.of(ExactAmount.of(d("12"))), d("1"), true, d("10.00"));
    assertThat(sheet.comparison().costPercent().rounded(2)).isEqualTo(d("120.00"));
    assertThat(sheet.comparison().grossMargin().rounded(2)).isEqualTo(d("-2.00"));
  }

  @Test
  void anIncompleteSheetExposesNoValue() {
    CostSheet sheet = CostSheet.of(Arrays.asList(ExactAmount.of(d("1")), null), d("1"), true, d("10"));
    assertThat(sheet).isEqualTo(new CostSheet(Coverage.INCOMPLETE, 1, null, null, null));
    assertThat(CostSheet.of(List.of(), d("1"), true, d("10"))).isEqualTo(new CostSheet(Coverage.EMPTY, 0, null, null, null));
  }

  @Test
  void comparesOnlyWithASellableYieldAndAPositivePrice() {
    List<ExactAmount> items = List.of(ExactAmount.of(d("1")));
    assertThat(CostSheet.of(items, d("2"), false, d("10")).comparison()).isNull();
    assertThat(CostSheet.of(items, d("2"), true, null).comparison()).isNull();
    assertThat(CostSheet.of(items, d("2"), true, d("0")).comparison()).isNull();
    CostSheet withoutYield = CostSheet.of(items, null, false, d("10"));
    assertThat(withoutYield.total().rounded(2)).isEqualTo(d("1.00"));
    assertThat(withoutYield.perYieldUnit()).isNull();
  }

  private static ReferenceCost mass(String amount, String quantity, String unit) {
    return ReferenceCost.parse(amount, "BRL", quantity, unit, MeasurementDimension.MASS);
  }

  private static BigDecimal d(String value) {
    return new BigDecimal(value);
  }

  private static String code(org.assertj.core.api.ThrowableAssert.ThrowingCallable call) {
    return catchThrowableOfType(CostRuleViolation.class, call).code();
  }
}
