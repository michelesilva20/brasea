package dev.emilabs.brasea.operations.menu.domain;

/**
 * Violação de regra do cardápio. O código é estável e chega ao Problem Details. A mensagem é
 * segura para o usuário: não carrega SQL nem dado de outro tenant ou unidade.
 */
public final class MenuRuleViolation extends RuntimeException {

  private final String code;
  private final boolean conflict;

  private MenuRuleViolation(String code, String message, boolean conflict) {
    super(message);
    this.code = code;
    this.conflict = conflict;
  }

  public String code() {
    return code;
  }

  /** Verdadeiro para conflito de estado (409); falso para entrada inválida (400). */
  public boolean conflict() {
    return conflict;
  }

  public static MenuRuleViolation validation(String message) {
    return new MenuRuleViolation("MENU_VALIDATION_FAILED", message, false);
  }

  public static MenuRuleViolation invalidPrice(String message) {
    return new MenuRuleViolation("INVALID_PRICE", message, false);
  }

  public static MenuRuleViolation invalidOrder(String message) {
    return new MenuRuleViolation("INVALID_MENU_ORDER", message, false);
  }

  public static MenuRuleViolation productArchived() {
    return new MenuRuleViolation("PRODUCT_ARCHIVED", "O produto está arquivado e não pode entrar no cardápio.", true);
  }

  public static MenuRuleViolation categoryArchived() {
    return new MenuRuleViolation("CATEGORY_ARCHIVED", "A categoria do produto está arquivada.", true);
  }

  public static MenuRuleViolation alreadyOnMenu() {
    return new MenuRuleViolation("PRODUCT_ALREADY_ON_MENU", "O produto já está no cardápio desta unidade.", true);
  }
}
