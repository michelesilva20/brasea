package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

public final class ListAccessibleBusinessUnits {

  private final OrganizationStore store;

  public ListAccessibleBusinessUnits(OrganizationStore store) {
    this.store = store;
  }

  public String execute(UserProfile profile, UUID organizationId) {
    OrganizationAccess.requireOwner(store, profile, organizationId);
    return BusinessJson.units(store.listUnits(profile.id(), organizationId));
  }
}
