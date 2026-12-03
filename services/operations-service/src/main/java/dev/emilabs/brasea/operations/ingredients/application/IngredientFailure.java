package dev.emilabs.brasea.operations.ingredients.application;

/** Falha de aplicação de ingredientes com status HTTP e código estável (RFC 9457). */
public final class IngredientFailure extends RuntimeException {

  private final int status;
  private final String code;

  private IngredientFailure(int status, String code, String detail) {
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

  public static IngredientFailure ingredientNotFound() {
    return new IngredientFailure(404, "INGREDIENT_NOT_FOUND", "O ingrediente não foi encontrado.");
  }

  public static IngredientFailure categoryNotFound() {
    return new IngredientFailure(404, "INGREDIENT_CATEGORY_NOT_FOUND", "A categoria de ingredientes não foi encontrada.");
  }

  public static IngredientFailure nameConflict() {
    return new IngredientFailure(409, "INGREDIENT_NAME_CONFLICT", "Já existe um ingrediente com este nome na organização.");
  }

  public static IngredientFailure codeConflict() {
    return new IngredientFailure(409, "INGREDIENT_CODE_CONFLICT", "Já existe um ingrediente com este código na organização.");
  }

  public static IngredientFailure categoryNameConflict() {
    return new IngredientFailure(
        409, "INGREDIENT_CATEGORY_NAME_CONFLICT", "Já existe uma categoria de ingredientes com este nome na organização.");
  }

  public static IngredientFailure versionRequired() {
    return new IngredientFailure(428, "VERSION_REQUIRED", "Informe a versão atual no cabeçalho If-Match.");
  }

  public static IngredientFailure versionConflict() {
    return new IngredientFailure(412, "VERSION_CONFLICT", "Outra alteração chegou antes. Recarregue e tente de novo.");
  }

  public static IngredientFailure idempotencyKeyRequired() {
    return new IngredientFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static IngredientFailure idempotencyConflict() {
    return new IngredientFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static IngredientFailure invalidQuery(String detail) {
    return new IngredientFailure(400, "INVALID_QUERY", detail);
  }
}
