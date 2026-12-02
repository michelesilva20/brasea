package dev.emilabs.brasea.operations.catalog.application;

/** Falha de aplicação do catálogo com status HTTP e código estável (RFC 9457). */
public final class CatalogFailure extends RuntimeException {

  private final int status;
  private final String code;

  private CatalogFailure(int status, String code, String detail) {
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

  public static CatalogFailure productNotFound() {
    return new CatalogFailure(404, "PRODUCT_NOT_FOUND", "O produto não foi encontrado.");
  }

  public static CatalogFailure categoryNotFound() {
    return new CatalogFailure(404, "CATEGORY_NOT_FOUND", "A categoria não foi encontrada.");
  }

  public static CatalogFailure skuConflict() {
    return new CatalogFailure(409, "PRODUCT_SKU_CONFLICT", "Já existe um produto com este SKU na organização.");
  }

  public static CatalogFailure categoryNameConflict() {
    return new CatalogFailure(409, "CATEGORY_NAME_CONFLICT", "Já existe uma categoria com este nome na organização.");
  }

  public static CatalogFailure versionRequired() {
    return new CatalogFailure(428, "VERSION_REQUIRED", "Informe a versão atual no cabeçalho If-Match.");
  }

  public static CatalogFailure versionConflict() {
    return new CatalogFailure(412, "VERSION_CONFLICT", "Outra alteração chegou antes. Recarregue e tente de novo.");
  }

  public static CatalogFailure idempotencyKeyRequired() {
    return new CatalogFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static CatalogFailure idempotencyConflict() {
    return new CatalogFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static CatalogFailure invalidQuery(String detail) {
    return new CatalogFailure(400, "INVALID_QUERY", detail);
  }

  public static CatalogFailure invalidRequest(String code, String detail) {
    return new CatalogFailure(400, code, detail);
  }
}
