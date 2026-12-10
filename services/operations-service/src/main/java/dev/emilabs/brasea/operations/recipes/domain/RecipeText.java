package dev.emilabs.brasea.operations.recipes.domain;

import java.text.Normalizer;
import java.util.Locale;

/**
 * Normalização textual de fichas técnicas: NFC, sem controles. Mesmas regras de Catalog e
 * Ingredients, repetidas aqui porque o domínio de um módulo não depende do domínio de outro.
 */
public final class RecipeText {

  public static final int NAME_MIN = 2;
  public static final int NAME_MAX = 120;
  public static final int DESCRIPTION_MAX = 500;
  public static final int STEP_MAX = 1000;
  public static final int NOTES_MAX = 2000;

  private RecipeText() {}

  /** Nome em uma linha, espaços colapsados. */
  public static String name(String value) {
    if (value == null) {
      throw RecipeRuleViolation.validation("O nome da ficha técnica é obrigatório.");
    }
    String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).strip().replaceAll("\\s+", " ");
    if (normalized.codePoints().anyMatch(Character::isISOControl)) {
      throw RecipeRuleViolation.validation("O nome da ficha técnica contém caracteres inválidos.");
    }
    int length = normalized.codePointCount(0, normalized.length());
    if (length < NAME_MIN || length > NAME_MAX) {
      throw RecipeRuleViolation.validation(
          "O nome da ficha técnica precisa ter de " + NAME_MIN + " a " + NAME_MAX + " caracteres.");
    }
    return normalized;
  }

  public static String key(String normalizedName) {
    return normalizedName.toLowerCase(Locale.ROOT);
  }

  /** Texto opcional com quebras de linha. Branco vira ausência. */
  public static String multiline(String value, int max, String field) {
    if (value == null) {
      return null;
    }
    String normalized = Normalizer.normalize(value, Normalizer.Form.NFC).replace("\r\n", "\n").strip();
    if (normalized.isEmpty()) {
      return null;
    }
    if (normalized.codePoints().anyMatch(point -> point != '\n' && Character.isISOControl(point))) {
      throw RecipeRuleViolation.validation(field + " contém caracteres inválidos.");
    }
    if (normalized.codePointCount(0, normalized.length()) > max) {
      throw RecipeRuleViolation.validation(field + " aceita até " + max + " caracteres.");
    }
    return normalized;
  }

  public static String description(String value) {
    return multiline(value, DESCRIPTION_MAX, "A descrição");
  }

  public static String notes(String value) {
    return multiline(value, NOTES_MAX, "As observações");
  }

  /** Passo do modo de preparo: obrigatório, até 1000 caracteres. */
  public static String step(String value, int position) {
    String normalized = multiline(value, STEP_MAX, "O passo " + (position + 1));
    if (normalized == null) {
      throw RecipeRuleViolation.validation("O passo " + (position + 1) + " está vazio.");
    }
    return normalized;
  }
}
