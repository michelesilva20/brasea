package dev.emilabs.brasea.operations.ingredients.domain.shared;

import java.text.Normalizer;
import java.util.Locale;
import java.util.function.Function;

/**
 * Normalização textual de ingredientes: NFC, sem controles, espaços colapsados. Mesmas regras
 * do catálogo, mantidas aqui porque o domínio de um módulo não depende do domínio de outro.
 */
public final class IngredientText {

  public static final int DESCRIPTION_MAX = 500;

  private IngredientText() {}

  public static String singleLine(
      String value, int min, int max, String field, Function<String, IngredientRuleViolation> error) {
    if (value == null) {
      throw error.apply(field + " é obrigatório.");
    }
    String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
    if (normalized.codePoints().anyMatch(Character::isISOControl)) {
      throw error.apply(field + " contém caracteres inválidos.");
    }
    int length = normalized.codePointCount(0, normalized.length());
    if (length < min || length > max) {
      throw error.apply(field + " precisa ter de " + min + " a " + max + " caracteres.");
    }
    return normalized;
  }

  /** Descrição opcional. Branco vira ausência. Quebras de linha são preservadas. */
  public static String description(String value, Function<String, IngredientRuleViolation> error) {
    if (value == null) {
      return null;
    }
    String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).replace("\r\n", "\n").strip();
    if (normalized.isEmpty()) {
      return null;
    }
    if (normalized.codePoints().anyMatch(point -> point != '\n' && Character.isISOControl(point))) {
      throw error.apply("A descrição contém caracteres inválidos.");
    }
    if (normalized.codePointCount(0, normalized.length()) > DESCRIPTION_MAX) {
      throw error.apply("A descrição aceita até " + DESCRIPTION_MAX + " caracteres.");
    }
    return normalized;
  }

  public static String key(String normalized) {
    return normalized.toLowerCase(Locale.ROOT);
  }
}
