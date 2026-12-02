package dev.emilabs.brasea.identity.profile.domain;

public class ProfileSuspendedException extends RuntimeException {

  public ProfileSuspendedException() {
    super("O perfil está suspenso.");
  }
}
