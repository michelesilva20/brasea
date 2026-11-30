package dev.emilabs.brasea.identity.organization.domain;

public class OrganizationCreationDisabledException extends RuntimeException {

  public OrganizationCreationDisabledException() {
    super("A criação de organização não está habilitada neste ambiente.");
  }
}
