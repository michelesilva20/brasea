package dev.emilabs.brasea.identity.profile.domain;

public class ProfileNotFoundException extends RuntimeException {

  public ProfileNotFoundException() {
    super("Perfil não encontrado.");
  }
}
