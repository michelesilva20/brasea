package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessTimeZone;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitName;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.BusinessType;
import dev.emilabs.brasea.identity.organization.domain.CountryCode;
import dev.emilabs.brasea.identity.organization.domain.CurrencyCode;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyConflictException;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyKey;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyRetryException;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationCreationDisabledException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationName;
import dev.emilabs.brasea.identity.profile.domain.ProfileStatus;
import dev.emilabs.brasea.identity.profile.domain.ProfileSuspendedException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.List;
import java.util.UUID;

public final class CreateOrganizationWithFirstUnit {

  static final String OPERATION = "create-organization";

  private final OrganizationStore store;
  private final Clock clock;
  private final boolean creationEnabled;

  public CreateOrganizationWithFirstUnit(OrganizationStore store, Clock clock, boolean creationEnabled) {
    this.store = store;
    this.clock = clock;
    this.creationEnabled = creationEnabled;
  }

  public String execute(UserProfile profile, OnboardingCommand command, String idempotencyKey, String correlationId) {
    if (profile.status() != ProfileStatus.ACTIVE) {
      throw new ProfileSuspendedException();
    }
    if (!creationEnabled) {
      throw new OrganizationCreationDisabledException();
    }
    String key = new IdempotencyKey(idempotencyKey).value();
    String hash = RequestHash.of(
        command.organizationName(),
        command.businessType(),
        command.countryCode(),
        command.defaultCurrency(),
        command.unitName(),
        command.city() == null ? "" : command.city(),
        command.timeZone());
    var replay = store.findIdempotent(profile.id(), OPERATION, key, hash);
    if (replay.isPresent()) {
      return replay.get();
    }
    var now = clock.instant();
    Organization organization = Organization.open(
        UUID.randomUUID(),
        new OrganizationName(command.organizationName()),
        BusinessType.parse(command.businessType()),
        new CountryCode(command.countryCode()),
        new CurrencyCode(command.defaultCurrency()),
        now);
    Membership membership = Membership.owner(UUID.randomUUID(), organization.id(), profile.id(), now);
    BusinessUnit unit = BusinessUnit.open(
        UUID.randomUUID(),
        organization.id(),
        new BusinessUnitName(command.unitName()),
        command.city(),
        new BusinessTimeZone(command.timeZone()),
        now);
    try {
      return store.insertOnboarding(
          profile.id(),
          organization,
          membership,
          unit,
          List.of(
              OrganizationAudit.created(organization.id(), profile.id(), correlationId, now),
              OrganizationAudit.ownerCreated(organization.id(), profile.id(), correlationId, now),
              OrganizationAudit.unitCreated(organization.id(), unit.id(), profile.id(), correlationId, now)),
          OPERATION,
          key,
          hash);
    } catch (IdempotencyRetryException race) {
      return store.findIdempotent(profile.id(), OPERATION, key, hash).orElseThrow(IdempotencyConflictException::new);
    }
  }
}
