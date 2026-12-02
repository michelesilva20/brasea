package dev.emilabs.brasea.identity.profile.domain;

public class ProfileVersionConflictException extends RuntimeException {

  public ProfileVersionConflictException() {
    super("O perfil foi alterado por outra operação.");
  }
}
