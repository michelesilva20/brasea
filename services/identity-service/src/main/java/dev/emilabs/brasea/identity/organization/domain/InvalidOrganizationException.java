package dev.emilabs.brasea.identity.organization.domain;

public class InvalidOrganizationException extends RuntimeException {

  public InvalidOrganizationException(String message) {
    super(message);
  }
}
