package dev.emilabs.brasea.operations.recipes.domain;

/**
 * Violação de regra de fichas técnicas. O código é estável e chega ao Problem Details. A
 * mensagem é segura para o usuário: não carrega SQL nem dado de outro tenant.
 */
public final class RecipeRuleViolation extends RuntimeException {

  public static final String VALIDATION_FAILED = "RECIPE_VALIDATION_FAILED";
  public static final String INVALID_QUANTITY = "INVALID_QUANTITY";
  public static final String INCOMPATIBLE_UNIT = "INCOMPATIBLE_UNIT";
  public static final String DUPLICATE_INGREDIENT = "DUPLICATE_INGREDIENT";
  public static final String INGREDIENT_ARCHIVED = "INGREDIENT_ARCHIVED";
  public static final String PRODUCT_ARCHIVED = "PRODUCT_ARCHIVED";
  public static final String RECIPE_ARCHIVED = "RECIPE_ARCHIVED";
  public static final String RECIPE_EMPTY = "RECIPE_EMPTY";
  public static final String RECIPE_UNCHANGED = "RECIPE_UNCHANGED";

  private final String code;

  public RecipeRuleViolation(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }

  /** 409 para conflitos com o estado atual; 400 para entradas inválidas. */
  public boolean conflict() {
    return switch (code) {
      case INGREDIENT_ARCHIVED, PRODUCT_ARCHIVED, RECIPE_ARCHIVED, RECIPE_EMPTY, RECIPE_UNCHANGED -> true;
      default -> false;
    };
  }

  public static RecipeRuleViolation validation(String message) {
    return new RecipeRuleViolation(VALIDATION_FAILED, message);
  }

  public static RecipeRuleViolation quantity(String message) {
    return new RecipeRuleViolation(INVALID_QUANTITY, message);
  }

  public static RecipeRuleViolation incompatibleUnit(String message) {
    return new RecipeRuleViolation(INCOMPATIBLE_UNIT, message);
  }

  public static RecipeRuleViolation duplicateIngredient() {
    return new RecipeRuleViolation(DUPLICATE_INGREDIENT, "Cada ingrediente aparece uma única vez na ficha.");
  }

  public static RecipeRuleViolation ingredientArchived() {
    return new RecipeRuleViolation(
        INGREDIENT_ARCHIVED, "Há ingrediente arquivado na ficha. Remova-o ou reative-o antes de salvar ou publicar.");
  }

  public static RecipeRuleViolation productArchived() {
    return new RecipeRuleViolation(PRODUCT_ARCHIVED, "O produto está arquivado e não pode receber ficha técnica.");
  }

  public static RecipeRuleViolation recipeArchived() {
    return new RecipeRuleViolation(RECIPE_ARCHIVED, "A ficha técnica está arquivada. Reative-a para alterar.");
  }

  public static RecipeRuleViolation recipeEmpty() {
    return new RecipeRuleViolation(
        RECIPE_EMPTY, "Para publicar, informe o rendimento e ao menos um ingrediente no rascunho.");
  }

  public static RecipeRuleViolation recipeUnchanged() {
    return new RecipeRuleViolation(RECIPE_UNCHANGED, "O rascunho não mudou desde a última versão publicada.");
  }
}
