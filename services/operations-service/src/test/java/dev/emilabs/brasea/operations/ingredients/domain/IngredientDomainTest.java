package dev.emilabs.brasea.operations.ingredients.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategory;
import dev.emilabs.brasea.operations.ingredients.domain.category.IngredientCategoryName;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.Ingredient;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientCode;
import dev.emilabs.brasea.operations.ingredients.domain.ingredient.IngredientName;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Invariantes do ingrediente e da categoria de ingredientes, sem Spring. */
class IngredientDomainTest {

  private final Instant now = Instant.parse("2026-12-03T12:00:00Z");
  private final UUID organization = UUID.randomUUID();

  private Ingredient flour() {
    return Ingredient.create(UUID.randomUUID(), organization, null, new IngredientName("  Farinha   de trigo "), null,
        IngredientCode.optional(" far-01 "), MeasurementDimension.MASS, MeasurementUnit.KG, now);
  }

  @Test
  void createsActiveIngredientWithNormalizedNameAndCode() {
    Ingredient flour = flour();
    assertThat(flour.name().value()).isEqualTo("Farinha de trigo");
    assertThat(flour.name().key()).isEqualTo("farinha de trigo");
    assertThat(flour.code().value()).isEqualTo("FAR-01");
    assertThat(flour.status()).isEqualTo(IngredientStatus.ACTIVE);
    assertThat(flour.version()).isZero();
    assertThat(flour.dimension()).isEqualTo(MeasurementDimension.MASS);
    assertThat(flour.baseUnit()).isEqualTo(MeasurementUnit.KG);
    assertThat(flour.categoryId()).isNull();
    assertThat(flour.createdAt()).isEqualTo(flour.updatedAt());
  }

  @Test
  void baseUnitMustBelongToTheDimension() {
    assertThatThrownBy(() -> Ingredient.create(UUID.randomUUID(), organization, null, new IngredientName("Leite"), null, null,
        MeasurementDimension.MASS, MeasurementUnit.L, now))
        .isInstanceOf(IngredientRuleViolation.class)
        .extracting("code").isEqualTo(IngredientRuleViolation.INCOMPATIBLE_UNIT);
    assertThatThrownBy(() -> Ingredient.create(UUID.randomUUID(), organization, null, new IngredientName("Ovo"), null, null,
        MeasurementDimension.COUNT, MeasurementUnit.G, now))
        .extracting("code").isEqualTo(IngredientRuleViolation.INCOMPATIBLE_UNIT);
    assertThatThrownBy(() -> Ingredient.create(UUID.randomUUID(), null, null, new IngredientName("Ovo"), null, null,
        MeasurementDimension.COUNT, MeasurementUnit.UNIT, now))
        .extracting("code").isEqualTo(IngredientRuleViolation.INGREDIENT_VALIDATION_FAILED);
  }

  @Test
  void namesAndCodesAreValidated() {
    assertThatThrownBy(() -> new IngredientName("A")).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> new IngredientName("x".repeat(121))).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> new IngredientName("Sal\u0007")).isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> new IngredientName(null)).isInstanceOf(IngredientRuleViolation.class);
    assertThat(new IngredientName("Açúcar").key()).isEqualTo("açúcar");
    assertThat(IngredientCode.optional("  ")).isNull();
    assertThat(IngredientCode.optional(null)).isNull();
    assertThat(new IngredientCode("a.b_c-1").value()).isEqualTo("A.B_C-1");
    for (String invalid : new String[] {"-ABC", "ABC-", "A B", "Ç01", "x".repeat(33), "A/B"}) {
      assertThatThrownBy(() -> new IngredientCode(invalid)).isInstanceOf(IngredientRuleViolation.class);
    }
    assertThatThrownBy(() -> new IngredientCategoryName(" ")).isInstanceOf(IngredientRuleViolation.class)
        .extracting("code").isEqualTo(IngredientRuleViolation.CATEGORY_VALIDATION_FAILED);
  }

  @Test
  void updateWithoutEffectiveChangeKeepsVersion() {
    Ingredient flour = flour();
    var changed = flour.update(new Ingredient.Changes(
        new IngredientName("Farinha de trigo"), true, new IngredientCode("far-01"), true, null, true, "  ",
        MeasurementUnit.KG), now.plusSeconds(10));
    assertThat(changed).isEmpty();
    assertThat(flour.version()).isZero();
    assertThat(flour.updatedAt()).isEqualTo(now);
  }

  @Test
  void updateAppliesOnlyWhatChangesAndAllowsSameDimensionUnit() {
    Ingredient flour = flour();
    UUID category = UUID.randomUUID();
    var changed = flour.update(new Ingredient.Changes(
        null, true, null, true, category, true, "Tipo 1", MeasurementUnit.G), now.plusSeconds(10));
    assertThat(changed).containsExactly("code", "categoryId", "description", "baseUnit");
    assertThat(flour.version()).isEqualTo(1);
    assertThat(flour.code()).isNull();
    assertThat(flour.baseUnit()).isEqualTo(MeasurementUnit.G);
    assertThat(flour.dimension()).isEqualTo(MeasurementDimension.MASS);
    assertThat(flour.updatedAt()).isEqualTo(now.plusSeconds(10));
  }

  @Test
  void dimensionCannotChangeAfterCreation() {
    Ingredient flour = flour();
    assertThatThrownBy(() -> flour.update(new Ingredient.Changes(
        new IngredientName("Outro nome"), false, null, false, null, false, null, MeasurementUnit.ML), now.plusSeconds(5)))
        .isInstanceOf(IngredientRuleViolation.class)
        .extracting("code").isEqualTo(IngredientRuleViolation.DIMENSION_IMMUTABLE);
    // Nada foi aplicado parcialmente.
    assertThat(flour.name().value()).isEqualTo("Farinha de trigo");
    assertThat(flour.version()).isZero();
  }

  @Test
  void lifecycleArchivesAndReactivatesIdempotently() {
    Ingredient flour = flour();
    assertThat(flour.archive(now.plusSeconds(1))).containsExactly("status");
    assertThat(flour.archive(now.plusSeconds(2))).isEmpty();
    assertThat(flour.version()).isEqualTo(1);
    assertThat(flour.status()).isEqualTo(IngredientStatus.ARCHIVED);
    assertThat(flour.reactivate(now.plusSeconds(3))).containsExactly("status");
    assertThat(flour.reactivate(now.plusSeconds(4))).isEmpty();
    assertThat(flour.version()).isEqualTo(2);
  }

  @Test
  void restoreRejectsIncoherentState() {
    assertThatThrownBy(() -> Ingredient.restore(UUID.randomUUID(), organization, null, new IngredientName("Sal"), null, null,
        MeasurementDimension.MASS, MeasurementUnit.G, IngredientStatus.ACTIVE, now, now.minusSeconds(1), 0))
        .isInstanceOf(IngredientRuleViolation.class);
    assertThatThrownBy(() -> Ingredient.restore(UUID.randomUUID(), organization, null, new IngredientName("Sal"), null, null,
        MeasurementDimension.MASS, MeasurementUnit.G, IngredientStatus.ACTIVE, now, now, -1))
        .isInstanceOf(IngredientRuleViolation.class);
  }

  @Test
  void categoryRefusesArchiveInUseAndArchivedCategoryRejectsIngredients() {
    IngredientCategory dairy = IngredientCategory.create(UUID.randomUUID(), organization,
        new IngredientCategoryName(" Laticínios "), "Leites e queijos", now);
    assertThat(dairy.name().value()).isEqualTo("Laticínios");
    assertThat(dairy.update(new IngredientCategoryName("Laticínios"), true, "Leites e queijos", now)).isEmpty();
    assertThatThrownBy(() -> dairy.archive(2, now.plusSeconds(1)))
        .extracting("code").isEqualTo(IngredientRuleViolation.CATEGORY_IN_USE);
    assertThat(dairy.status()).isEqualTo(IngredientStatus.ACTIVE);
    dairy.requireAcceptsIngredients();
    assertThat(dairy.archive(0, now.plusSeconds(2))).containsExactly("status");
    assertThatThrownBy(dairy::requireAcceptsIngredients)
        .extracting("code").isEqualTo(IngredientRuleViolation.CATEGORY_ARCHIVED);
    assertThat(dairy.reactivate(now.plusSeconds(3))).containsExactly("status");
    assertThat(dairy.update(new IngredientCategoryName("Lácteos"), true, null, now.plusSeconds(4)))
        .containsExactly("name", "description");
    assertThat(dairy.version()).isEqualTo(3);
  }
}
