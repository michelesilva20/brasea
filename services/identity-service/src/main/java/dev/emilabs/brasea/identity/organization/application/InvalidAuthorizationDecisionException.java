package dev.emilabs.brasea.identity.organization.application;

public class InvalidAuthorizationDecisionException extends RuntimeException {

  public InvalidAuthorizationDecisionException(String detail) {
    super(detail);
  }
}
