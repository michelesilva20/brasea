package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessTimeZone;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitName;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyConflictException;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyKey;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyRetryException;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.time.Clock;
import java.util.UUID;

public final class CreateBusinessUnit {

  static final String OPERATION = "create-business-unit";

  private final OrganizationStore store;
  private final Clock clock;

  public CreateBusinessUnit(OrganizationStore store, Clock clock) {
    this.store = store;
    this.clock = clock;
  }

  public String execute(
      UserProfile profile, UUID organizationId, String displayName, String city, String timeZone, String idempotencyKey, String correlationId) {
    Organization organization = OrganizationAccess.requireOwner(store, profile, organizationId);
    organization.requireActive();
    String key = new IdempotencyKey(idempotencyKey).value();
    String hash = RequestHash.of(organizationId.toString(), displayName, city == null ? "" : city, timeZone);
    var replay = store.findIdempotent(profile.id(), OPERATION, key, hash);
    if (replay.isPresent()) {
      return replay.get();
    }
    var now = clock.instant();
    BusinessUnit unit = BusinessUnit.open(
        UUID.randomUUID(), organization.id(), new BusinessUnitName(displayName), city, new BusinessTimeZone(timeZone), now);
    try {
      return store.insertUnit(
          profile.id(),
          unit,
          OrganizationAudit.unitCreated(organization.id(), unit.id(), profile.id(), correlationId, now),
          OPERATION,
          key,
          hash);
    } catch (IdempotencyRetryException race) {
      return store.findIdempotent(profile.id(), OPERATION, key, hash).orElseThrow(IdempotencyConflictException::new);
    }
  }
}
