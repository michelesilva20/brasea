package dev.emilabs.brasea.identity.organization.application.port;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface OrganizationStore {

  Optional<String> findIdempotent(UUID profileId, String operation, String key, String requestHash);

  String insertOnboarding(
      UUID profileId,
      Organization organization,
      Membership membership,
      BusinessUnit unit,
      List<OrganizationAudit> audits,
      String operation,
      String key,
      String requestHash);

  List<Organization> list(UUID profileId);

  Optional<Organization> find(UUID profileId, UUID organizationId);

  Optional<Membership> findMembership(UUID profileId, UUID organizationId);

  Organization update(UUID profileId, Organization organization, long expectedVersion, OrganizationAudit audit);

  List<BusinessUnit> listUnits(UUID profileId, UUID organizationId);

  Optional<BusinessUnit> findUnit(UUID profileId, UUID organizationId, UUID unitId);

  String insertUnit(
      UUID profileId, BusinessUnit unit, OrganizationAudit audit, String operation, String key, String requestHash);

  BusinessUnit updateUnit(UUID profileId, BusinessUnit unit, long expectedVersion, OrganizationAudit audit);
}
