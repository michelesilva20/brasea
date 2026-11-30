package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

public final class GetAccessibleOrganization {

  private final OrganizationStore store;

  public GetAccessibleOrganization(OrganizationStore store) {
    this.store = store;
  }

  public Organization execute(UserProfile profile, UUID organizationId) {
    return OrganizationAccess.requireOwner(store, profile, organizationId);
  }
}
