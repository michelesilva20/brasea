package dev.emilabs.brasea.identity.organization.domain;

import java.util.regex.Pattern;

public record IdempotencyKey(String value) {

  private static final Pattern PATTERN = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  public IdempotencyKey {
    if (value == null || !PATTERN.matcher(value).matches()) {
      throw new InvalidOrganizationException("A chave de idempotência precisa ter de 16 a 80 caracteres seguros.");
    }
  }
}
