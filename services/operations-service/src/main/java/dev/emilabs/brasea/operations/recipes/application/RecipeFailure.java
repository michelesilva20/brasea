package dev.emilabs.brasea.operations.recipes.application;

/** Falha de aplicação de fichas técnicas com status HTTP e código estável (RFC 9457). */
public final class RecipeFailure extends RuntimeException {

  private final int status;
  private final String code;

  private RecipeFailure(int status, String code, String detail) {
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

  public static RecipeFailure recipeNotFound() {
    return new RecipeFailure(404, "RECIPE_NOT_FOUND", "A ficha técnica não foi encontrada.");
  }

  public static RecipeFailure versionNotFound() {
    return new RecipeFailure(404, "RECIPE_VERSION_NOT_FOUND", "A versão da ficha técnica não foi encontrada.");
  }

  public static RecipeFailure productNotFound() {
    return new RecipeFailure(404, "PRODUCT_NOT_FOUND", "O produto não foi encontrado.");
  }

  public static RecipeFailure ingredientNotFound() {
    return new RecipeFailure(404, "INGREDIENT_NOT_FOUND", "Um dos ingredientes não foi encontrado.");
  }

  public static RecipeFailure nameConflict() {
    return new RecipeFailure(409, "RECIPE_NAME_CONFLICT", "Já existe uma ficha técnica com este nome na organização.");
  }

  public static RecipeFailure productAlreadyHasRecipe() {
    return new RecipeFailure(409, "PRODUCT_ALREADY_HAS_RECIPE", "Este produto já tem uma ficha técnica ativa.");
  }

  public static RecipeFailure versionRequired() {
    return new RecipeFailure(428, "VERSION_REQUIRED", "Informe a versão atual no cabeçalho If-Match.");
  }

  public static RecipeFailure versionConflict() {
    return new RecipeFailure(412, "VERSION_CONFLICT", "Outra alteração chegou antes. Recarregue e tente de novo.");
  }

  public static RecipeFailure idempotencyKeyRequired() {
    return new RecipeFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static RecipeFailure idempotencyConflict() {
    return new RecipeFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static RecipeFailure invalidQuery(String detail) {
    return new RecipeFailure(400, "INVALID_QUERY", detail);
  }
}
