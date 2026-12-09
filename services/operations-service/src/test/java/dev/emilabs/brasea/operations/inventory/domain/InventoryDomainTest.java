package dev.emilabs.brasea.operations.inventory.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class InventoryDomainTest {

  private static BigDecimal d(String value) {
    return new BigDecimal(value);
  }

  private static String code(Runnable action) {
    try {
      action.run();
      return "OK";
    } catch (InventoryRuleViolation violation) {
      return violation.code();
    }
  }

  @Test
  void quantitiesAreExactDecimalTextWithinTheLimits() {
    assertThat(StockLedger.quantity("1.25")).isEqualByComparingTo("1.25");
    assertThat(StockLedger.quantity("999999999999.999999")).isEqualByComparingTo("999999999999.999999");
    for (String invalid : new String[] {null, "", "-1", "1,5", "1e3", "1.1234567", "1234567890123", " 1", "NaN", "0x10"}) {
      assertThat(code(() -> StockLedger.quantity(invalid))).as(String.valueOf(invalid)).isEqualTo("INVALID_QUANTITY");
    }
  }

  @Test
  void canonicalConversionIsExactAndRefusesInsteadOfRounding() {
    assertThat(StockLedger.canonical(d("2.5"), MeasurementUnit.KG, MeasurementDimension.MASS)).isEqualByComparingTo("2500");
    assertThat(StockLedger.canonical(d("250"), MeasurementUnit.MG, MeasurementDimension.MASS)).isEqualByComparingTo("0.25");
    assertThat(StockLedger.canonical(d("0.001"), MeasurementUnit.MG, MeasurementDimension.MASS)).isEqualByComparingTo("0.000001");
    assertThat(StockLedger.canonical(d("1.5"), MeasurementUnit.L, MeasurementDimension.VOLUME)).isEqualByComparingTo("1500");
    assertThat(StockLedger.canonical(d("2500"), MeasurementUnit.KG, MeasurementDimension.MASS).scale()).isZero();
    assertThat(code(() -> StockLedger.canonical(d("0.0001"), MeasurementUnit.MG, MeasurementDimension.MASS)))
        .isEqualTo("INVALID_QUANTITY");
    assertThat(code(() -> StockLedger.canonical(d("1"), MeasurementUnit.L, MeasurementDimension.MASS)))
        .isEqualTo("INCOMPATIBLE_UNIT");
    assertThat(code(() -> StockLedger.canonical(d("1"), MeasurementUnit.UNIT, MeasurementDimension.VOLUME)))
        .isEqualTo("INCOMPATIBLE_UNIT");
  }

  @Test
  void countedIngredientsAcceptOnlyWholeUnits() {
    assertThat(StockLedger.canonical(d("12"), MeasurementUnit.UNIT, MeasurementDimension.COUNT)).isEqualByComparingTo("12");
    assertThat(StockLedger.canonical(d("12.000"), MeasurementUnit.UNIT, MeasurementDimension.COUNT)).isEqualByComparingTo("12");
    assertThat(code(() -> StockLedger.canonical(d("1.5"), MeasurementUnit.UNIT, MeasurementDimension.COUNT)))
        .isEqualTo("INVALID_QUANTITY");
  }

  @Test
  void inflowsAndOutflowsMoveTheBalanceAndNeverBelowZero() {
    var receipt = StockLedger.record(MovementType.RECEIPT, d("0"), d("1000"));
    assertThat(receipt.delta()).isEqualByComparingTo("1000");
    assertThat(receipt.balanceAfter()).isEqualByComparingTo("1000");
    var adjustIn = StockLedger.record(MovementType.ADJUSTMENT_IN, d("1000"), d("0.5"));
    assertThat(adjustIn.balanceAfter()).isEqualByComparingTo("1000.5");
    var loss = StockLedger.record(MovementType.LOSS, d("1000.5"), d("1000.5"));
    assertThat(loss.delta()).isEqualByComparingTo("-1000.5");
    assertThat(loss.balanceAfter()).isEqualByComparingTo("0");
    assertThat(code(() -> StockLedger.record(MovementType.ADJUSTMENT_OUT, d("10"), d("10.000001"))))
        .isEqualTo("INSUFFICIENT_STOCK");
    assertThat(code(() -> StockLedger.record(MovementType.LOSS, d("0"), d("1")))).isEqualTo("INSUFFICIENT_STOCK");
    for (MovementType type : new MovementType[] {MovementType.RECEIPT, MovementType.ADJUSTMENT_IN,
        MovementType.ADJUSTMENT_OUT, MovementType.LOSS}) {
      assertThat(code(() -> StockLedger.record(type, d("5"), d("0")))).as(type.name()).isEqualTo("INVALID_QUANTITY");
    }
    assertThat(code(() -> StockLedger.record(MovementType.REVERSAL, d("5"), d("1")))).isEqualTo("INVENTORY_VALIDATION_FAILED");
  }

  @Test
  void countRecordsTheDifferenceToTheCountedValueIncludingZero() {
    var lower = StockLedger.record(MovementType.COUNT, d("10"), d("7.5"));
    assertThat(lower.delta()).isEqualByComparingTo("-2.5");
    assertThat(lower.balanceAfter()).isEqualByComparingTo("7.5");
    var higher = StockLedger.record(MovementType.COUNT, d("10"), d("12"));
    assertThat(higher.delta()).isEqualByComparingTo("2");
    var same = StockLedger.record(MovementType.COUNT, d("10"), d("10.000"));
    assertThat(same.delta()).isEqualByComparingTo("0");
    assertThat(same.balanceAfter()).isEqualByComparingTo("10");
    var empty = StockLedger.record(MovementType.COUNT, d("3"), d("0"));
    assertThat(empty.balanceAfter()).isEqualByComparingTo("0");
  }

  @Test
  void balanceIsCappedAtFifteenIntegerDigits() {
    assertThat(code(() -> StockLedger.record(MovementType.RECEIPT, StockLedger.MAX_BALANCE, d("0.000001"))))
        .isEqualTo("INVALID_QUANTITY");
  }

  @Test
  void reversalUndoesTheOriginalEffectOnceAndNeverGoesNegative() {
    var reverseReceipt = StockLedger.reverse(MovementType.RECEIPT, d("1000"), d("1200"));
    assertThat(reverseReceipt.delta()).isEqualByComparingTo("-1000");
    assertThat(reverseReceipt.balanceAfter()).isEqualByComparingTo("200");
    var reverseLoss = StockLedger.reverse(MovementType.LOSS, d("-30"), d("0"));
    assertThat(reverseLoss.balanceAfter()).isEqualByComparingTo("30");
    assertThat(code(() -> StockLedger.reverse(MovementType.RECEIPT, d("1000"), d("999")))).isEqualTo("INSUFFICIENT_STOCK");
    assertThat(code(() -> StockLedger.reverse(MovementType.REVERSAL, d("-5"), d("10")))).isEqualTo("MOVEMENT_NOT_REVERSIBLE");
    assertThat(code(() -> StockLedger.reverse(MovementType.COUNT, d("0"), d("10")))).isEqualTo("MOVEMENT_NOT_REVERSIBLE");
  }

  @Test
  void archivedIngredientsRefuseOnlyInflows() {
    assertThat(code(() -> StockLedger.requireAccepts(MovementType.RECEIPT, true))).isEqualTo("INGREDIENT_ARCHIVED");
    assertThat(code(() -> StockLedger.requireAccepts(MovementType.ADJUSTMENT_IN, true))).isEqualTo("INGREDIENT_ARCHIVED");
    for (MovementType type : new MovementType[] {MovementType.ADJUSTMENT_OUT, MovementType.LOSS, MovementType.COUNT,
        MovementType.REVERSAL}) {
      assertThat(code(() -> StockLedger.requireAccepts(type, true))).as(type.name()).isEqualTo("OK");
    }
    assertThat(code(() -> StockLedger.requireAccepts(MovementType.RECEIPT, false))).isEqualTo("OK");
  }

  @Test
  void reasonsAreRequiredWhereTheMissionSaysSo() {
    assertThat(StockLedger.reason(MovementType.RECEIPT, "  ")).isNull();
    assertThat(StockLedger.reason(MovementType.COUNT, null)).isNull();
    assertThat(StockLedger.reason(MovementType.LOSS, "  Queda no chão  ")).isEqualTo("Queda no chão");
    for (MovementType type : new MovementType[] {MovementType.ADJUSTMENT_IN, MovementType.ADJUSTMENT_OUT,
        MovementType.LOSS, MovementType.REVERSAL}) {
      assertThat(code(() -> StockLedger.reason(type, " "))).as(type.name()).isEqualTo("INVENTORY_VALIDATION_FAILED");
      assertThat(code(() -> StockLedger.reason(type, "ab"))).as(type.name()).isEqualTo("INVENTORY_VALIDATION_FAILED");
    }
    assertThat(code(() -> StockLedger.reason(MovementType.RECEIPT, "x".repeat(281)))).isEqualTo("INVENTORY_VALIDATION_FAILED");
    assertThat(code(() -> StockLedger.reason(MovementType.RECEIPT, "nota\u0000"))).isEqualTo("INVENTORY_VALIDATION_FAILED");
  }

  @Test
  void typesMapToTheApprovedPermissionsAndReversalIsNotRecordable() {
    assertThat(MovementType.LOSS.countOrLoss()).isTrue();
    assertThat(MovementType.COUNT.countOrLoss()).isTrue();
    assertThat(MovementType.RECEIPT.countOrLoss()).isFalse();
    assertThat(MovementType.ADJUSTMENT_OUT.countOrLoss()).isFalse();
    assertThat(MovementType.parseRecordable("COUNT")).isEqualTo(MovementType.COUNT);
    assertThatThrownBy(() -> MovementType.parseRecordable("REVERSAL")).isInstanceOf(InventoryRuleViolation.class);
    assertThatThrownBy(() -> MovementType.parseRecordable("CONSUMPTION")).isInstanceOf(InventoryRuleViolation.class);
    assertThatThrownBy(() -> MovementType.parseRecordable("receipt")).isInstanceOf(InventoryRuleViolation.class);
  }

  @Test
  void displayConvertsTheCanonicalBalanceToTheBaseUnitExactly() {
    assertThat(StockLedger.display(d("2500"), MeasurementUnit.KG).toPlainString()).isEqualTo("2.5");
    assertThat(StockLedger.display(d("0.000001"), MeasurementUnit.KG).toPlainString()).isEqualTo("0.000000001");
    assertThat(StockLedger.display(d("1.5"), MeasurementUnit.MG).toPlainString()).isEqualTo("1500");
    assertThat(StockLedger.display(d("0"), MeasurementUnit.L).toPlainString()).isEqualTo("0");
  }
}
