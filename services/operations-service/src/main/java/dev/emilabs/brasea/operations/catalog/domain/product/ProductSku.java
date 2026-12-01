package dev.emilabs.brasea.operations.catalog.domain.product;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * Identificador comercial informado pela pessoa (proposta técnica: sem geração automática,
 * porque o Product Bible e o PRD não foram recuperados). Normalização: sem espaços nas pontas
 * e maiúsculas. 1 a 32 caracteres de A–Z, 0–9, ponto, hífen e sublinhado, começando e
 * terminando em letra ou número. Único dentro da organização (constraint no PostgreSQL).
 * Não é prova de autorização.
 */
public record ProductSku(String value) {

  public static final int MAX = 32;
  private static final Pattern PATTERN = Pattern.compile("[A-Z0-9](?:[A-Z0-9._-]{0,30}[A-Z0-9])?");

  public ProductSku {
    if (value == null) {
      throw CatalogRuleViolation.product("O SKU é obrigatório.");
    }
    value = value.strip().toUpperCase(Locale.ROOT);
    if (!PATTERN.matcher(value).matches()) {
      throw CatalogRuleViolation.product(
          "O SKU aceita de 1 a 32 letras, números, ponto, hífen ou sublinhado, começando e terminando com letra ou número.");
    }
  }
}
