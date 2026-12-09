package dev.emilabs.brasea.operations.ingredients.domain.ingredient;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Código interno opcional do ingrediente, informado pela pessoa (proposta técnica: sem geração
 * automática, porque Product Bible e PRD não foram recuperados). Mesma forma do SKU do catálogo:
 * maiúsculas, 1 a 32 caracteres de A–Z, 0–9, ponto, hífen e sublinhado, começando e terminando
 * em letra ou número. Único dentro da organização quando informado.
 */
public record IngredientCode(String value) {

  public static final int MAX = 32;
  private static final Pattern PATTERN = Pattern.compile("[A-Z0-9](?:[A-Z0-9._-]{0,30}[A-Z0-9])?");

  public IngredientCode {
    if (value == null) {
      throw IngredientRuleViolation.ingredient("O código é obrigatório quando informado.");
    }
    value = value.strip().toUpperCase(Locale.ROOT);
    if (!PATTERN.matcher(value).matches()) {
      throw IngredientRuleViolation.ingredient(
          "O código aceita de 1 a 32 letras, números, ponto, hífen ou sublinhado, começando e terminando com letra ou número.");
    }
  }

  /** Texto ausente ou em branco significa "sem código". */
  public static IngredientCode optional(String value) {
    return value == null || value.isBlank() ? null : new IngredientCode(value);
  }
}
