package dev.emilabs.brasea.identity.businessunit.domain;

public class InvalidBusinessUnitException extends RuntimeException {

  public InvalidBusinessUnitException(String message) {
    super(message);
  }
}
