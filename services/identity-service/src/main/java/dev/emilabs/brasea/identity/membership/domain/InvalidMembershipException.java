package dev.emilabs.brasea.identity.membership.domain;

public class InvalidMembershipException extends RuntimeException {

  public InvalidMembershipException(String message) {
    super(message);
  }
}
