package dev.emilabs.brasea.identity.profile.domain;

public class ProvisioningDisabledException extends RuntimeException {

  public ProvisioningDisabledException() {
    super("O provisionamento de perfil não está habilitado.");
  }
}
