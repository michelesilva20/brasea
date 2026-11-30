package dev.emilabs.brasea.identity.organization.domain;

public class MembershipAssignmentDisabledException extends RuntimeException {

  public MembershipAssignmentDisabledException() {
    super("A associação de membros existentes está indisponível.");
  }
}
