package dev.emilabs.brasea.operations.catalog.domain.shared;

/**
 * Violação de regra do catálogo. O código é estável e chega ao Problem Details.
 * A mensagem é segura para o usuário: não carrega SQL nem dado de outro tenant.
 */
public final class CatalogRuleViolation extends RuntimeException {

  public static final String PRODUCT_VALIDATION_FAILED = "PRODUCT_VALIDATION_FAILED";
  public static final String CATEGORY_VALIDATION_FAILED = "CATEGORY_VALIDATION_FAILED";
  public static final String CATEGORY_IN_USE = "CATEGORY_IN_USE";
  public static final String CATEGORY_ARCHIVED = "CATEGORY_ARCHIVED";

  private final String code;

  public CatalogRuleViolation(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }

  public static CatalogRuleViolation product(String message) {
    return new CatalogRuleViolation(PRODUCT_VALIDATION_FAILED, message);
  }

  public static CatalogRuleViolation category(String message) {
    return new CatalogRuleViolation(CATEGORY_VALIDATION_FAILED, message);
  }
}
