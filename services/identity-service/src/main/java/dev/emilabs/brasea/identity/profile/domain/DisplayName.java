package dev.emilabs.brasea.identity.profile.domain;

public record DisplayName(String value) {

  public DisplayName {
    if (value == null) {
      throw new InvalidProfileException("O nome de apresentação é obrigatório.");
    }
    value = value.trim().replaceAll("\\s+", " ");
    if (value.length() < 2 || value.length() > 80 || value.chars().anyMatch(ch -> ch < 32)) {
      throw new InvalidProfileException("O nome de apresentação precisa ter entre 2 e 80 caracteres.");
    }
  }
}
