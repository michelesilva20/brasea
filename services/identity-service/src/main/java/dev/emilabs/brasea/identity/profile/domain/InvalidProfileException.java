package dev.emilabs.brasea.identity.profile.domain;

public class InvalidProfileException extends RuntimeException {

  public InvalidProfileException(String message) {
    super(message);
  }
}
