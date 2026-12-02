package dev.emilabs.brasea.identity.profile.domain;

/** Cópia informativa de uma claim. Não é identificador e não volta ao provedor. */
public record EmailAddress(String value, boolean verified) {

  public EmailAddress {
    if (value == null || value.isBlank()) {
      value = null;
      verified = false;
    } else {
      value = value.trim();
      if (value.length() > 254 || value.contains(" ") || !value.contains("@")) {
        value = null;
        verified = false;
      }
    }
  }

  public static EmailAddress absent() {
    return new EmailAddress(null, false);
  }
}
