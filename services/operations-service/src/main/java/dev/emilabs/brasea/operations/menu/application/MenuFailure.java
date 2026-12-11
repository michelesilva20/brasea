package dev.emilabs.brasea.operations.menu.application;

/** Falha de aplicação do cardápio com status HTTP e código estável (RFC 9457). */
public final class MenuFailure extends RuntimeException {

  private final int status;
  private final String code;

  private MenuFailure(int status, String code, String detail) {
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

  public static MenuFailure unitRequired() {
    return new MenuFailure(400, "UNIT_CONTEXT_REQUIRED", "Informe a unidade de negócio do cardápio.");
  }

  public static MenuFailure itemNotFound() {
    return new MenuFailure(404, "MENU_ITEM_NOT_FOUND", "O item não está no cardápio desta unidade.");
  }

  public static MenuFailure productNotFound() {
    return new MenuFailure(404, "PRODUCT_NOT_FOUND", "O produto não foi encontrado.");
  }

  public static MenuFailure versionRequired() {
    return new MenuFailure(428, "VERSION_REQUIRED", "Informe a versão atual no cabeçalho If-Match.");
  }

  public static MenuFailure versionConflict() {
    return new MenuFailure(412, "VERSION_CONFLICT", "Outra alteração chegou antes. Recarregue e tente de novo.");
  }

  public static MenuFailure idempotencyKeyRequired() {
    return new MenuFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static MenuFailure idempotencyConflict() {
    return new MenuFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static MenuFailure invalidQuery(String detail) {
    return new MenuFailure(400, "INVALID_QUERY", detail);
  }
}
