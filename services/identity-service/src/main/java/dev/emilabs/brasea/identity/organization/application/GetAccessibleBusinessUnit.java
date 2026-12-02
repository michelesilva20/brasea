package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitNotFoundException;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

public final class GetAccessibleBusinessUnit {

  private final OrganizationStore store;

  public GetAccessibleBusinessUnit(OrganizationStore store) {
    this.store = store;
  }

  public BusinessUnit execute(UserProfile profile, UUID organizationId, UUID unitId) {
    OrganizationAccess.requireOwner(store, profile, organizationId);
    return store.findUnit(profile.id(), organizationId, unitId).orElseThrow(BusinessUnitNotFoundException::new);
  }
}
