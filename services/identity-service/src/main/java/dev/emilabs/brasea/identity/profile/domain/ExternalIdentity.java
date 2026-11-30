package dev.emilabs.brasea.identity.profile.domain;

/** Vínculo imutável com o principal validado. E-mail e username não identificam a pessoa. */
public record ExternalIdentity(String issuer, String subject) {

  public ExternalIdentity {
    if (issuer == null || !issuer.matches("https?://\\S{1,240}")) {
      throw new InvalidProfileException("A identidade externa precisa de um issuer absoluto.");
    }
    if (subject == null || subject.isBlank() || subject.length() > 255) {
      throw new InvalidProfileException("A identidade externa precisa de um subject.");
    }
    issuer = issuer.trim();
    subject = subject.trim();
  }
}
