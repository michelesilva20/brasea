package dev.emilabs.brasea.identity.organization.domain;

public record OrganizationName(String value) {

  public OrganizationName {
    if (value == null) {
      throw new InvalidOrganizationException("O nome da organização é obrigatório.");
    }
    value = value.trim().replaceAll("\\s+", " ");
    if (value.length() < 2 || value.length() > 80 || value.chars().anyMatch(ch -> ch < 32)) {
      throw new InvalidOrganizationException("O nome da organização precisa ter entre 2 e 80 caracteres.");
    }
  }
}
