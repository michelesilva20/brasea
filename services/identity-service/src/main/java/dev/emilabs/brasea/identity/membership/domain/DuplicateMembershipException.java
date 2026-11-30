package dev.emilabs.brasea.identity.membership.domain;

public class DuplicateMembershipException extends RuntimeException {

  public DuplicateMembershipException() {
    super("Esse perfil já possui vínculo nesta organização.");
  }
}
