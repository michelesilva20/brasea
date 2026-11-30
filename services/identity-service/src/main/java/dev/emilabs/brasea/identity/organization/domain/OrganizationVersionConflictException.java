package dev.emilabs.brasea.identity.organization.domain;

public class OrganizationVersionConflictException extends RuntimeException {

  public OrganizationVersionConflictException() {
    super("A versão enviada não corresponde ao recurso atual.");
  }
}
