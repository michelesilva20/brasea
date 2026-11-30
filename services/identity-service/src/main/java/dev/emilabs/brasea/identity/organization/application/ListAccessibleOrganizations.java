package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;

public final class ListAccessibleOrganizations {

  private final OrganizationStore store;

  public ListAccessibleOrganizations(OrganizationStore store) {
    this.store = store;
  }

  public String execute(UserProfile profile) {
    OrganizationAccess.requireActiveProfile(profile);
    String items = store.list(profile.id()).stream().map(BusinessJson::organization).reduce((left, right) -> left + "," + right).orElse("");
    return "[" + items + "]";
  }
}
