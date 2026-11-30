package dev.emilabs.brasea.identity.organization.domain;

import java.util.Locale;
import java.util.Set;

public record CountryCode(String value) {

  private static final Set<String> COUNTRIES = Set.of(Locale.getISOCountries());

  public CountryCode {
    if (value == null || !COUNTRIES.contains(value.trim().toUpperCase(Locale.ROOT))) {
      throw new InvalidOrganizationException("O país precisa ser um código ISO 3166 de duas letras.");
    }
    value = value.trim().toUpperCase(Locale.ROOT);
  }
}
