package dev.emilabs.brasea.operations.catalog.domain.shared;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * Valor monetário de catálogo. Proposta técnica ENG-014 (sem regra homologada de produto):
 * <ul>
 *   <li>moeda autorizada: BRL (Brazil First, DEC-014); outras moedas são rejeitadas até haver regra;</li>
 *   <li>escala máxima 2; entradas com mais casas são rejeitadas, nunca arredondadas;</li>
 *   <li>valor mínimo 0,01 (preço zero rejeitado) e máximo 999.999,99.</li>
 * </ul>
 * O valor é sempre normalizado para escala 2 sem perda (apenas acrescenta zeros).
 */
public record Money(BigDecimal amount, String currency) {

  public static final Set<String> AUTHORIZED_CURRENCIES = Set.of("BRL");
  public static final BigDecimal MINIMUM = new BigDecimal("0.01");
  public static final BigDecimal MAXIMUM = new BigDecimal("999999.99");

  private static final Pattern DECIMAL = Pattern.compile("\\d{1,6}(\\.\\d{1,2})?");

  public Money {
    if (amount == null || currency == null) {
      throw CatalogRuleViolation.product("Informe valor e moeda do preço base.");
    }
    if (!AUTHORIZED_CURRENCIES.contains(currency)) {
      throw CatalogRuleViolation.product("A moeda do preço base não está autorizada.");
    }
    if (amount.stripTrailingZeros().scale() > 2) {
      throw CatalogRuleViolation.product("O preço base aceita no máximo duas casas decimais.");
    }
    if (amount.compareTo(MINIMUM) < 0) {
      throw CatalogRuleViolation.product("O preço base precisa ser maior que zero.");
    }
    if (amount.compareTo(MAXIMUM) > 0) {
      throw CatalogRuleViolation.product("O preço base excede o limite permitido.");
    }
    amount = amount.setScale(2, RoundingMode.UNNECESSARY);
  }

  /** Lê o contrato textual ("12.50"). Não aceita notação científica, sinal ou vírgula. */
  public static Money parse(String amount, String currency) {
    if (amount == null || !DECIMAL.matcher(amount).matches()) {
      throw CatalogRuleViolation.product("O preço base precisa ser um decimal com ponto e até duas casas.");
    }
    return new Money(new BigDecimal(amount), currency);
  }

  public String plain() {
    return amount.toPlainString();
  }

  public boolean sameAs(Money other) {
    return other != null && currency.equals(other.currency) && amount.compareTo(other.amount) == 0;
  }

  @Override
  public boolean equals(Object other) {
    return other instanceof Money money && sameAs(money);
  }

  @Override
  public int hashCode() {
    return Objects.hash(amount.stripTrailingZeros(), currency);
  }
}
