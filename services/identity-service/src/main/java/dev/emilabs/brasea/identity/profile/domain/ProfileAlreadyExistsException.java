package dev.emilabs.brasea.identity.profile.domain;

public class ProfileAlreadyExistsException extends RuntimeException {

  public ProfileAlreadyExistsException() {
    super("O perfil já existe.");
  }
}
