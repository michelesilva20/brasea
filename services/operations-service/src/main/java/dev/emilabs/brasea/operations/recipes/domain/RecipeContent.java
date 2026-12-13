package dev.emilabs.brasea.operations.recipes.domain;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Conteúdo de uma ficha: rendimento, itens, passos e observações. É o mesmo formato no
 * rascunho e nas versões publicadas. Itens guardam a quantidade como informada e convertida
 * exatamente para a unidade canônica da dimensão do ingrediente.
 */
public record RecipeContent(RecipeYield yield, List<Item> items, List<String> steps, String notes) {

  public static final int MAX_ITEMS = 100;
  public static final int MAX_STEPS = 50;

  /** Ingrediente como Recipes o enxerga: identidade, dimensão e se está arquivado. */
  public record IngredientRef(UUID id, MeasurementDimension dimension, boolean archived) {}

  /** Item do rascunho ou da versão. */
  public record Item(UUID ingredientId, BigDecimal quantity, MeasurementUnit unit, BigDecimal canonicalQuantity) {

    public Item {
      if (ingredientId == null || quantity == null || unit == null || canonicalQuantity == null) {
        throw RecipeRuleViolation.validation("O item da ficha está incompleto.");
      }
      quantity = RecipeQuantities.normalize(quantity);
      canonicalQuantity = RecipeQuantities.normalize(canonicalQuantity);
    }

    boolean sameAs(Item other) {
      return ingredientId.equals(other.ingredientId) && unit == other.unit
          && quantity.compareTo(other.quantity) == 0 && canonicalQuantity.compareTo(other.canonicalQuantity) == 0;
    }
  }

  /** Item pedido pelo cliente, antes da validação. */
  public record ItemInput(UUID ingredientId, String quantity, String unit) {}

  public RecipeContent {
    items = List.copyOf(items == null ? List.of() : items);
    steps = List.copyOf(steps == null ? List.of() : steps);
  }

  public static RecipeContent empty() {
    return new RecipeContent(null, List.of(), List.of(), null);
  }

  /**
   * Valida um rascunho novo. Todo ingrediente precisa existir na organização (a ausência é
   * tratada pelo chamador), estar ativo (P7) e usar unidade da sua dimensão. Sem repetição.
   */
  public static RecipeContent draft(
      RecipeYield yield, List<ItemInput> inputs, List<String> rawSteps, String rawNotes,
      Map<UUID, IngredientRef> ingredients) {
    List<ItemInput> requested = inputs == null ? List.of() : inputs;
    if (requested.size() > MAX_ITEMS) {
      throw RecipeRuleViolation.validation("A ficha aceita até " + MAX_ITEMS + " ingredientes.");
    }
    List<String> stepsIn = rawSteps == null ? List.of() : rawSteps;
    if (stepsIn.size() > MAX_STEPS) {
      throw RecipeRuleViolation.validation("O modo de preparo aceita até " + MAX_STEPS + " passos.");
    }
    Set<UUID> seen = new HashSet<>();
    List<Item> items = new ArrayList<>();
    for (ItemInput input : requested) {
      if (input == null || input.ingredientId() == null) {
        throw RecipeRuleViolation.validation("Informe o ingrediente de cada item.");
      }
      if (!seen.add(input.ingredientId())) {
        throw RecipeRuleViolation.duplicateIngredient();
      }
      IngredientRef ingredient = ingredients.get(input.ingredientId());
      if (ingredient == null) {
        throw new IllegalArgumentException("Ingrediente não resolvido pelo chamador.");
      }
      if (ingredient.archived()) {
        throw RecipeRuleViolation.ingredientArchived();
      }
      MeasurementUnit unit = RecipeQuantities.unit(input.unit());
      BigDecimal quantity = RecipeQuantities.parse(input.quantity(), "A quantidade");
      BigDecimal canonical = RecipeQuantities.canonical(quantity, unit, ingredient.dimension());
      items.add(new Item(ingredient.id(), quantity, unit, canonical));
    }
    List<String> steps = new ArrayList<>();
    for (int position = 0; position < stepsIn.size(); position++) {
      steps.add(RecipeText.step(stepsIn.get(position), position));
    }
    return new RecipeContent(yield, items, steps, RecipeText.notes(rawNotes));
  }

  /** Pronto para publicar: rendimento e ao menos um item. */
  public boolean publishable() {
    return yield != null && !items.isEmpty();
  }

  public Set<UUID> ingredientIds() {
    Set<UUID> ids = new HashSet<>();
    items.forEach(item -> ids.add(item.ingredientId()));
    return ids;
  }

  /** Mesmo conteúdo, comparando decimais pelo valor (1.50 = 1.5). */
  public boolean sameAs(RecipeContent other) {
    if (other == null || !Objects.equals(yield, other.yield) || !Objects.equals(notes, other.notes)
        || !steps.equals(other.steps) || items.size() != other.items.size()) {
      return false;
    }
    for (int index = 0; index < items.size(); index++) {
      if (!items.get(index).sameAs(other.items.get(index))) {
        return false;
      }
    }
    return true;
  }
}
