package dev.emilabs.brasea.identity.organization.domain;

public class OrganizationNotFoundException extends RuntimeException {

  public OrganizationNotFoundException() {
    super("A organização não está acessível para este perfil.");
  }
}
