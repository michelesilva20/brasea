package dev.emilabs.brasea.operations.recipes.domain;

import java.math.BigDecimal;

/**
 * Rendimento da ficha (P4): quantidade positiva em porções (PORTION, inteiro) ou numa unidade
 * de medida (decimal exato, até 6 casas). UNIT, como unidade contada, também só aceita inteiro.
 */
public record RecipeYield(BigDecimal quantity, Unit unit) {

  public enum Unit {
    PORTION, G, KG, ML, L, UNIT;

    public boolean integral() {
      return this == PORTION || this == UNIT;
    }

    public static Unit parse(String value) {
      if (value != null) {
        for (Unit unit : values()) {
          if (unit.name().equals(value)) {
            return unit;
          }
        }
      }
      throw RecipeRuleViolation.validation("Unidade de rendimento inválida. Use PORTION, G, KG, ML, L ou UNIT.");
    }
  }

  public RecipeYield {
    if (quantity == null || unit == null) {
      throw RecipeRuleViolation.validation("Informe a quantidade e a unidade do rendimento.");
    }
    quantity = RecipeQuantities.normalize(quantity);
    if (quantity.signum() <= 0) {
      throw RecipeRuleViolation.quantity("O rendimento precisa ser maior que zero.");
    }
    if (quantity.scale() > RecipeQuantities.SCALE) {
      throw RecipeRuleViolation.quantity("O rendimento aceita no máximo 6 casas decimais.");
    }
    if (unit.integral() && quantity.scale() > 0) {
      throw RecipeRuleViolation.quantity("Rendimento em porções ou unidades aceita só números inteiros.");
    }
  }

  public static RecipeYield parse(String quantity, String unit) {
    return new RecipeYield(RecipeQuantities.parse(quantity, "O rendimento"), Unit.parse(unit));
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof RecipeYield yield && unit == yield.unit && quantity.compareTo(yield.quantity) == 0;
  }

  @Override
  public int hashCode() {
    return unit.hashCode() * 31 + quantity.hashCode();
  }
}
