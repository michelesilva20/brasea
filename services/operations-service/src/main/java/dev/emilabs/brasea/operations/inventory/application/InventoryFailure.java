package dev.emilabs.brasea.operations.inventory.application;

/** Falha de aplicação de estoque com status HTTP e código estável (RFC 9457). */
public final class InventoryFailure extends RuntimeException {

  private final int status;
  private final String code;

  private InventoryFailure(int status, String code, String detail) {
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

  public static InventoryFailure unitRequired() {
    return new InventoryFailure(400, "UNIT_CONTEXT_REQUIRED", "Informe a unidade de negócio do estoque.");
  }

  public static InventoryFailure ingredientNotFound() {
    return new InventoryFailure(404, "INGREDIENT_NOT_FOUND", "O ingrediente não foi encontrado.");
  }

  public static InventoryFailure movementNotFound() {
    return new InventoryFailure(404, "STOCK_MOVEMENT_NOT_FOUND", "A movimentação não foi encontrada.");
  }

  public static InventoryFailure idempotencyKeyRequired() {
    return new InventoryFailure(400, "IDEMPOTENCY_KEY_REQUIRED", "Informe Idempotency-Key com 16 a 80 caracteres seguros.");
  }

  public static InventoryFailure idempotencyConflict() {
    return new InventoryFailure(409, "IDEMPOTENCY_CONFLICT", "A chave de idempotência já foi usada com outro conteúdo.");
  }

  public static InventoryFailure invalidQuery(String detail) {
    return new InventoryFailure(400, "INVALID_QUERY", detail);
  }
}
