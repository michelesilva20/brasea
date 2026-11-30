package dev.emilabs.brasea.identity.organization.domain;

import java.util.Currency;
import java.util.Locale;

public record CurrencyCode(String value) {

  public CurrencyCode {
    if (value == null || value.isBlank()) {
      throw new InvalidOrganizationException("A moeda da organização é obrigatória.");
    }
    String normalized = value.trim().toUpperCase(Locale.ROOT);
    try {
      Currency.getInstance(normalized);
    } catch (IllegalArgumentException exception) {
      throw new InvalidOrganizationException("A moeda precisa ser um código ISO 4217.");
    }
    value = normalized;
  }
}
