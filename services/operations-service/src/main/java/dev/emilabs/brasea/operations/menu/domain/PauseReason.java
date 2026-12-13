package dev.emilabs.brasea.operations.menu.domain;

/** Motivo curto e opcional da pausa: até 120 caracteres, sem controle; vazio vira nulo. */
public final class PauseReason {

  public static final int MAX = 120;

  private PauseReason() {}

  public static String normalize(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.strip();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (trimmed.codePointCount(0, trimmed.length()) > MAX || trimmed.codePoints().anyMatch(Character::isISOControl)) {
      throw MenuRuleViolation.validation("O motivo da pausa aceita até " + MAX + " caracteres, sem quebras de linha.");
    }
    return trimmed;
  }
}
