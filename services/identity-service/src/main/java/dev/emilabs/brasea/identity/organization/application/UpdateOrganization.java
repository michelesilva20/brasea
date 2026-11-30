package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.BusinessType;
import dev.emilabs.brasea.identity.organization.domain.CountryCode;
import dev.emilabs.brasea.identity.organization.domain.CurrencyCode;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationName;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.ArrayList;
import java.util.UUID;

public final class UpdateOrganization {

  private final OrganizationStore store;
  private final Clock clock;

  public UpdateOrganization(OrganizationStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  public Organization execute(
      UserProfile profile,
      UUID organizationId,
      long expectedVersion,
      String displayName,
      String businessType,
      String countryCode,
      String defaultCurrency,
      String correlationId) {
    Organization current = OrganizationAccess.requireOwner(store, profile, organizationId);
    if (current.version() != expectedVersion) {
      throw new dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException();
    }
    Organization revised = current.revise(
        displayName == null ? current.displayName() : new OrganizationName(displayName),
        businessType == null ? current.businessType() : BusinessType.parse(businessType),
        countryCode == null ? current.countryCode() : new CountryCode(countryCode),
        defaultCurrency == null ? current.defaultCurrency() : new CurrencyCode(defaultCurrency),
        clock.instant());
    if (revised == current) {
      return current;
    }
    var changes = new ArrayList<String>();
    if (!current.displayName().equals(revised.displayName())) {
      changes.add("displayName");
    }
    if (current.businessType() != revised.businessType()) {
      changes.add("businessType");
    }
    if (!current.countryCode().equals(revised.countryCode())) {
      changes.add("countryCode");
    }
    if (!current.defaultCurrency().equals(revised.defaultCurrency())) {
      changes.add("defaultCurrency");
    }
    return store.update(
        profile.id(),
        revised,
        expectedVersion,
        OrganizationAudit.updated(current.id(), profile.id(), correlationId, String.join(",", changes), revised.updatedAt()));
  }
}
