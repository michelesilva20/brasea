package dev.emilabs.brasea.operations.inventory.domain;

/**
 * Violação de regra de estoque. O código é estável e chega ao Problem Details. A mensagem é
 * segura para o usuário: não carrega SQL nem dado de outro tenant.
 */
public final class InventoryRuleViolation extends RuntimeException {

  public static final String VALIDATION_FAILED = "INVENTORY_VALIDATION_FAILED";
  public static final String INVALID_QUANTITY = "INVALID_QUANTITY";
  public static final String INCOMPATIBLE_UNIT = "INCOMPATIBLE_UNIT";
  public static final String INSUFFICIENT_STOCK = "INSUFFICIENT_STOCK";
  public static final String INGREDIENT_ARCHIVED = "INGREDIENT_ARCHIVED";
  public static final String ALREADY_REVERSED = "MOVEMENT_ALREADY_REVERSED";
  public static final String NOT_REVERSIBLE = "MOVEMENT_NOT_REVERSIBLE";

  private final String code;

  public InventoryRuleViolation(String code, String message) {
    super(message);
    this.code = code;
  }

  public String code() {
    return code;
  }

  /** 409 para conflitos com o estado atual; 400 para entradas inválidas. */
  public boolean conflict() {
    return switch (code) {
      case INSUFFICIENT_STOCK, INGREDIENT_ARCHIVED, ALREADY_REVERSED, NOT_REVERSIBLE -> true;
      default -> false;
    };
  }

  public static InventoryRuleViolation validation(String message) {
    return new InventoryRuleViolation(VALIDATION_FAILED, message);
  }

  public static InventoryRuleViolation quantity(String message) {
    return new InventoryRuleViolation(INVALID_QUANTITY, message);
  }

  public static InventoryRuleViolation incompatibleUnit(String message) {
    return new InventoryRuleViolation(INCOMPATIBLE_UNIT, message);
  }

  public static InventoryRuleViolation insufficientStock() {
    return new InventoryRuleViolation(INSUFFICIENT_STOCK, "O saldo da unidade não cobre esta saída.");
  }

  public static InventoryRuleViolation ingredientArchived() {
    return new InventoryRuleViolation(
        INGREDIENT_ARCHIVED, "O ingrediente está arquivado e não recebe entradas. Saídas, perdas e contagens continuam permitidas.");
  }

  public static InventoryRuleViolation alreadyReversed() {
    return new InventoryRuleViolation(ALREADY_REVERSED, "Esta movimentação já foi estornada.");
  }

  public static InventoryRuleViolation notReversible(String message) {
    return new InventoryRuleViolation(NOT_REVERSIBLE, message);
  }
}
