package dev.emilabs.brasea.identity.organization.domain;

public class OrganizationAccessDeniedException extends RuntimeException {

  public OrganizationAccessDeniedException() {
    super("O vínculo ativo de proprietário não autoriza esta operação.");
  }
}
