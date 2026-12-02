package dev.emilabs.brasea.identity.organization.application;

public class BusinessUnitNotAuthorizedException extends RuntimeException {

  public BusinessUnitNotAuthorizedException() {
    super("A unidade não está autorizada para esta operação.");
  }
}
