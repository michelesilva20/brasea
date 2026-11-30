package dev.emilabs.brasea.identity.organization.domain;

public class OrganizationSuspendedException extends RuntimeException {

  public OrganizationSuspendedException() {
    super("A organização suspensa não aceita esta operação.");
  }
}
