package dev.emilabs.brasea.operations.catalog.domain.shared;

/** Status comum de produto e categoria. Não há exclusão física. */
public enum CatalogStatus {
  ACTIVE,
  ARCHIVED;

  public static CatalogStatus parse(String value, java.util.function.Function<String, CatalogRuleViolation> error) {
    if (value != null) {
      for (CatalogStatus status : values()) {
        if (status.name().equals(value)) {
          return status;
        }
      }
    }
    throw error.apply("Status inválido.");
  }
}
