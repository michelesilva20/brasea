package dev.emilabs.brasea.operations.ingredients.domain.shared;

/**
 * Violação de regra de ingredientes. O código é estável e chega ao Problem Details.
 * A mensagem é segura para o usuário: não carrega SQL nem dado de outro tenant.
 */
public final class IngredientRuleViolation extends RuntimeException {

  public static final String INGREDIENT_VALIDATION_FAILED = "INGREDIENT_VALIDATION_FAILED";
  public static final String CATEGORY_VALIDATION_FAILED = "INGREDIENT_CATEGORY_VALIDATION_FAILED";
  public static final String CATEGORY_IN_USE = "INGREDIENT_CATEGORY_IN_USE";
  public static final String CATEGORY_ARCHIVED = "INGREDIENT_CATEGORY_ARCHIVED";
  public static final String INCOMPATIBLE_UNIT = "INCOMPATIBLE_UNIT";
  public static final String DIMENSION_IMMUTABLE = "MEASUREMENT_DIMENSION_IMMUTABLE";
  public static final String QUANTITY_INVALID = "QUANTITY_INVALID";

  private final String code;

  public IngredientRuleViolation(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static IngredientRuleViolation ingredient(String message) {
    return new IngredientRuleViolation(INGREDIENT_VALIDATION_FAILED, message);
  }

  public static IngredientRuleViolation category(String message) {
    return new IngredientRuleViolation(CATEGORY_VALIDATION_FAILED, message);
  }

  public static IngredientRuleViolation incompatibleUnit(String message) {
    return new IngredientRuleViolation(INCOMPATIBLE_UNIT, message);
  }

  public static IngredientRuleViolation quantity(String message) {
    return new IngredientRuleViolation(QUANTITY_INVALID, message);
  }
}
