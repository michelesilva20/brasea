package dev.emilabs.brasea.operations.costing.domain;

/** Violação de regra de custo. Código estável; mensagem segura, sem SQL nem dado de outro tenant. */
public final class CostRuleViolation extends RuntimeException {

  private final String code;
  private final boolean conflict;

  private CostRuleViolation(String code, boolean conflict, String message) {
    super(message);
    this.code = code;
    this.conflict = conflict;
  }

  public String code() {
    return code;
  }

  /** 409 para conflito com o estado atual; 400 para entrada inválida. */
  public boolean conflict() {
    return conflict;
  }

  public static CostRuleViolation validation(String message) {
    return new CostRuleViolation("COST_VALIDATION_FAILED", false, message);
  }

  public static CostRuleViolation amount(String message) {
    return new CostRuleViolation("INVALID_AMOUNT", false, message);
  }

  public static CostRuleViolation quantity(String message) {
    return new CostRuleViolation("INVALID_QUANTITY", false, message);
  }

  public static CostRuleViolation incompatibleUnit() {
    return new CostRuleViolation("INCOMPATIBLE_UNIT", false, "A unidade não pertence à dimensão do ingrediente.");
  }

  public static CostRuleViolation ingredientArchived() {
    return new CostRuleViolation(
        "INGREDIENT_ARCHIVED", true, "O ingrediente está arquivado e não recebe custo novo. Reative-o para registrar.");
  }
}
