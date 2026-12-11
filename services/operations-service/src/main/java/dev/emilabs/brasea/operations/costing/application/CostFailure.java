package dev.emilabs.brasea.operations.costing.application;

/** Falha de aplicação de custo com status HTTP e código estável (RFC 9457). */
public final class CostFailure extends RuntimeException {

  private final int status;
  private final String code;

  private CostFailure(int status, String code, String detail) {
    super(detail);
    this.status = status;
    this.code = code;
  }

  public int status() {
    return status;
  }

  public String code() {
    return code;
  }

  public static CostFailure ingredientNotFound() {
    return new CostFailure(404, "INGREDIENT_NOT_FOUND", "O ingrediente não foi encontrado.");
  }

  public static CostFailure recipeNotFound() {
    return new CostFailure(404, "RECIPE_NOT_FOUND", "A ficha técnica não foi encontrada.");
  }

  public static CostFailure recipeVersionNotFound() {
    return new CostFailure(404, "RECIPE_VERSION_NOT_FOUND", "A ficha técnica ainda não tem versão publicada.");
  }

  public static CostFailure unitRequired() {
    return new CostFailure(400, "UNIT_CONTEXT_REQUIRED", "Informe a unidade do cardápio.");
  }

  public static CostFailure costConflict() {
    return new CostFailure(409, "COST_CONFLICT", "Outro custo foi registrado ao mesmo tempo. Confira e tente de novo.");
  }

  public static CostFailure idempotencyKeyRequired() {
    return new CostFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static CostFailure idempotencyConflict() {
    return new CostFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static CostFailure invalidQuery(String detail) {
    return new CostFailure(400, "INVALID_QUERY", detail);
  }
}
