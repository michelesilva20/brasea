package dev.emilabs.brasea.identity.businessunit.domain;

public record BusinessUnitName(String value) {

  public BusinessUnitName {
    if (value == null) {
      throw new InvalidBusinessUnitException("O nome da unidade é obrigatório.");
    }
    value = value.trim().replaceAll("\\s+", " ");
    if (value.length() < 2 || value.length() > 80 || value.chars().anyMatch(ch -> ch < 32)) {
      throw new InvalidBusinessUnitException("O nome da unidade precisa ter entre 2 e 80 caracteres.");
    }
  }
}
