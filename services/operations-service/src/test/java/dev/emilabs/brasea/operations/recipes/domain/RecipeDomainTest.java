package dev.emilabs.brasea.operations.recipes.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.IngredientRef;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.ItemInput;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RecipeDomainTest {

  private final Instant now = Instant.parse("2026-12-09T12:00:00Z");
  private final UUID flour = UUID.randomUUID();
  private final UUID milk = UUID.randomUUID();
  private final UUID egg = UUID.randomUUID();
  private final UUID oldSalt = UUID.randomUUID();
  private final Map<UUID, IngredientRef> refs = Map.of(
      flour, new IngredientRef(flour, MeasurementDimension.MASS, false),
      milk, new IngredientRef(milk, MeasurementDimension.VOLUME, false),
      egg, new IngredientRef(egg, MeasurementDimension.COUNT, false),
      oldSalt, new IngredientRef(oldSalt, MeasurementDimension.MASS, true));

  private RecipeContent content(List<ItemInput> items) {
    return RecipeContent.draft(RecipeYield.parse("10", "PORTION"), items, List.of("Misture", "Asse"), null, refs);
  }

  @Test
  void itemsAreConvertedExactlyToTheCanonicalUnitAndKeepTheInformedOne() {
    RecipeContent draft = content(List.of(
        new ItemInput(flour, "1.250", "KG"), new ItemInput(milk, "0.3", "L"), new ItemInput(egg, "3", "UNIT")));
    assertThat(draft.items()).extracting(RecipeContent.Item::unit)
        .containsExactly(MeasurementUnit.KG, MeasurementUnit.L, MeasurementUnit.UNIT);
    assertThat(draft.items().get(0).quantity()).isEqualByComparingTo("1.25");
    assertThat(draft.items().get(0).canonicalQuantity().toPlainString()).isEqualTo("1250");
    assertThat(draft.items().get(1).canonicalQuantity().toPlainString()).isEqualTo("300");
    assertThat(draft.items().get(2).canonicalQuantity().toPlainString()).isEqualTo("3");
    assertThat(RecipeContent.draft(null, List.of(new ItemInput(flour, "0.000001", "KG")), List.of(), null, refs)
        .items().get(0).canonicalQuantity().toPlainString()).isEqualTo("0.001");
    assertThat(draft.publishable()).isTrue();
  }

  @Test
  void invalidItemsAreRefusedWithStableCodes() {
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "1", "ML"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INCOMPATIBLE_UNIT);
    assertThatThrownBy(() -> content(List.of(new ItemInput(egg, "1.5", "UNIT"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "0", "G"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "-1", "G"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "1,5", "G"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "0.0000001", "MG"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "0.000001", "MG"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> content(List.of(new ItemInput(flour, "1", "G"), new ItemInput(flour, "2", "KG"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.DUPLICATE_INGREDIENT);
    assertThatThrownBy(() -> content(List.of(new ItemInput(oldSalt, "1", "G"))))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INGREDIENT_ARCHIVED);
  }

  @Test
  void yieldIsPositiveAndIntegralForPortionsAndUnits() {
    assertThat(RecipeYield.parse("2.500", "KG").quantity().toPlainString()).isEqualTo("2.5");
    assertThat(RecipeYield.parse("12", "PORTION")).isEqualTo(RecipeYield.parse("12.0", "PORTION"));
    assertThatThrownBy(() -> RecipeYield.parse("1.5", "PORTION"))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> RecipeYield.parse("2.5", "UNIT"))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> RecipeYield.parse("0", "G"))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
    assertThatThrownBy(() -> RecipeYield.parse("1", "MG"))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.VALIDATION_FAILED);
  }

  @Test
  void stepsAndNotesAreNormalizedAndLimited() {
    RecipeContent draft = RecipeContent.draft(null, List.of(), List.of("  Misture\r\n bem  "), "  ", refs);
    assertThat(draft.steps()).containsExactly("Misture\n bem");
    assertThat(draft.notes()).isNull();
    assertThat(draft.publishable()).isFalse();
    assertThatThrownBy(() -> RecipeContent.draft(null, List.of(), List.of(" "), null, refs))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.VALIDATION_FAILED);
    assertThatThrownBy(() -> RecipeContent.draft(null, List.of(), List.of("x".repeat(1001)), null, refs))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.VALIDATION_FAILED);
    assertThatThrownBy(() -> RecipeContent.draft(null, List.of(), java.util.Collections.nCopies(51, "passo"), null, refs))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.VALIDATION_FAILED);
  }

  @Test
  void contentComparesDecimalsByValue() {
    RecipeContent a = content(List.of(new ItemInput(flour, "1.50", "KG")));
    RecipeContent b = content(List.of(new ItemInput(flour, "1.5", "KG")));
    RecipeContent c = content(List.of(new ItemInput(flour, "1500", "G")));
    assertThat(a.sameAs(b)).isTrue();
    assertThat(a.sameAs(c)).isFalse();
    assertThat(a.sameAs(RecipeContent.empty())).isFalse();
  }

  @Test
  void draftAndPublicationFollowTheVersionLifecycle() {
    Recipe recipe = Recipe.create(UUID.randomUUID(), UUID.randomUUID(), "  Pão   de queijo ", null, null, now);
    assertThat(recipe.name()).isEqualTo("Pão de queijo");
    assertThat(recipe.nameKey()).isEqualTo("pão de queijo");
    assertThat(recipe.currentVersion()).isNull();
    assertThatThrownBy(() -> recipe.publish(RecipeContent.empty(), now))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.RECIPE_EMPTY);
    assertThat(recipe.draftSaved(false, now)).isEmpty();
    assertThat(recipe.version()).isZero();
    assertThat(recipe.draftSaved(true, now.plusSeconds(1))).containsExactly("draft");
    assertThat(recipe.draftDirty()).isTrue();
    RecipeContent draft = content(List.of(new ItemInput(flour, "1", "KG")));
    assertThat(recipe.publish(draft, now.plusSeconds(2))).isEqualTo(1);
    assertThat(recipe.draftDirty()).isFalse();
    assertThat(recipe.publishedAt()).isEqualTo(now.plusSeconds(2));
    assertThatThrownBy(() -> recipe.publish(draft, now.plusSeconds(3)))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.RECIPE_UNCHANGED);
    recipe.draftSaved(true, now.plusSeconds(4));
    assertThat(recipe.publish(draft, now.plusSeconds(5))).isEqualTo(2);
    assertThat(recipe.version()).isEqualTo(4);
  }

  @Test
  void archivedRecipesRefuseChangesUntilRestored() {
    Recipe recipe = Recipe.create(UUID.randomUUID(), UUID.randomUUID(), "Molho", "Base", null, now);
    assertThat(recipe.archive(now)).containsExactly("status");
    assertThat(recipe.archive(now)).isEmpty();
    assertThatThrownBy(() -> recipe.draftSaved(true, now))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.RECIPE_ARCHIVED);
    assertThatThrownBy(() -> recipe.update(new Recipe.Changes("Outro", false, null, false, null), now))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.RECIPE_ARCHIVED);
    assertThat(recipe.restoreActive(now)).containsExactly("status");
    UUID product = UUID.randomUUID();
    assertThat(recipe.update(new Recipe.Changes(null, true, null, true, product), now))
        .containsExactly("description", "productId");
    assertThat(recipe.description()).isNull();
    assertThat(recipe.productId()).isEqualTo(product);
  }

  @Test
  void quantitiesAreNeverRounded() {
    assertThat(RecipeQuantities.canonical(new BigDecimal("0.123456"), MeasurementUnit.G, MeasurementDimension.MASS)
        .toPlainString()).isEqualTo("0.123456");
    assertThatThrownBy(() -> RecipeQuantities.canonical(new BigDecimal("0.123456"), MeasurementUnit.MG, MeasurementDimension.MASS))
        .hasFieldOrPropertyWithValue("code", RecipeRuleViolation.INVALID_QUANTITY);
  }
}
