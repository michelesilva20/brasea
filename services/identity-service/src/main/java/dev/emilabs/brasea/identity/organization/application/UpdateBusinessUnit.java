package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessTimeZone;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitName;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Objects;
import java.util.UUID;

public final class UpdateBusinessUnit {

  private final OrganizationStore store;
  private final Clock clock;

  public UpdateBusinessUnit(OrganizationStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  public BusinessUnit execute(
      UserProfile profile,
      UUID organizationId,
      UUID unitId,
      long expectedVersion,
      String displayName,
      String city,
      boolean cityPresent,
      String timeZone,
      String correlationId) {
    var organization = OrganizationAccess.requireOwner(store, profile, organizationId);
    organization.requireActive();
    BusinessUnit current = new GetAccessibleBusinessUnit(store).execute(profile, organizationId, unitId);
    current.requireActive();
    if (current.version() != expectedVersion) {
      throw new OrganizationVersionConflictException();
    }
    BusinessUnit revised = current.revise(
        displayName == null ? current.displayName() : new BusinessUnitName(displayName),
        cityPresent ? city : current.city(),
        timeZone == null ? current.timeZone() : new BusinessTimeZone(timeZone),
        clock.instant());
    if (revised == current) {
      return current;
    }
    var changes = new ArrayList<String>();
    if (!current.displayName().equals(revised.displayName())) {
      changes.add("displayName");
    }
    if (!Objects.equals(current.city(), revised.city())) {
      changes.add("city");
    }
    if (!current.timeZone().equals(revised.timeZone())) {
      changes.add("timeZone");
    }
    return store.updateUnit(
        profile.id(),
        revised,
        expectedVersion,
        OrganizationAudit.unitUpdated(
            organization.id(), current.id(), profile.id(), correlationId, String.join(",", changes), revised.updatedAt()));
  }
}
