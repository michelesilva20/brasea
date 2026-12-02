package dev.emilabs.brasea.identity.businessunit.domain;

public class BusinessUnitNotFoundException extends RuntimeException {

  public BusinessUnitNotFoundException() {
    super("A unidade não está acessível nesta organização.");
  }
}
