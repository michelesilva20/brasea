package dev.emilabs.brasea.identity.organization.adapter.persistence;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessTimeZone;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitName;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitNotFoundException;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitStatus;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.membership.domain.MembershipStatus;
import dev.emilabs.brasea.identity.organization.application.BusinessJson;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.BusinessType;
import dev.emilabs.brasea.identity.organization.domain.CountryCode;
import dev.emilabs.brasea.identity.organization.domain.CurrencyCode;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyConflictException;
import dev.emilabs.brasea.identity.organization.domain.IdempotencyRetryException;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationName;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationStatus;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.orm.ObjectOptimisticLockingFailureException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Component
class JpaOrganizationStore implements OrganizationStore {

  private final OrganizationJpaRepository organizations;
  private final BusinessUnitJpaRepository units;
  private final MembershipJpaRepository memberships;
  private final OrganizationAuditJpaRepository audits;
  private final IdempotencyJpaRepository idempotency;
  private final TenantContext context;
  private final TransactionTemplate newTransaction;

  JpaOrganizationStore(
      OrganizationJpaRepository organizations,
      BusinessUnitJpaRepository units,
      MembershipJpaRepository memberships,
      OrganizationAuditJpaRepository audits,
      IdempotencyJpaRepository idempotency,
      TenantContext context,
      PlatformTransactionManager transactions) {
    this.organizations = organizations;
    this.units = units;
    this.memberships = memberships;
    this.audits = audits;
    this.idempotency = idempotency;
    this.context = context;
    this.newTransaction = new TransactionTemplate(transactions);
    this.newTransaction.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<String> findIdempotent(UUID profileId, String operation, String key, String requestHash) {
    context.apply(profileId, false);
    return idempotency.findByProfileIdAndOperationAndIdempotencyKey(profileId, operation, key).map(found -> {
      if (!found.requestHash().equals(requestHash)) {
        throw new IdempotencyConflictException();
      }
      return found.responseBody();
    });
  }

  @Override
  public String insertOnboarding(
      UUID profileId,
      Organization organization,
      Membership membership,
      BusinessUnit unit,
      List<OrganizationAudit> events,
      String operation,
      String key,
      String requestHash) {
    try {
      String body = newTransaction.execute(status -> {
        context.apply(profileId, true);
        organizations.saveAndFlush(toNewOrganization(organization, profileId));
        memberships.saveAndFlush(toNewMembership(membership));
        units.saveAndFlush(toNewUnit(unit));
        events.forEach(event -> audits.save(toAudit(event)));
        audits.flush();
        String json = BusinessJson.onboarding(organization, unit, membership);
        idempotency.saveAndFlush(IdempotencyEntity.create(
            profileId, operation, key, requestHash, 201, json, organization.createdAt()));
        return json;
      });
      if (body == null) {
        throw new OrganizationNotFoundException();
      }
      return body;
    } catch (RuntimeException exception) {
      if (hasCause(exception, DataIntegrityViolationException.class)) {
        throw new IdempotencyRetryException();
      }
      throw exception;
    }
  }

  @Override
  @Transactional(readOnly = true)
  public List<Organization> list(UUID profileId) {
    context.apply(profileId, false);
    return organizations.findAllByOrderByCreatedAtAsc().stream().map(JpaOrganizationStore::toOrganization).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Organization> find(UUID profileId, UUID organizationId) {
    context.apply(profileId, false);
    return organizations.findById(organizationId).map(JpaOrganizationStore::toOrganization);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<Membership> findMembership(UUID profileId, UUID organizationId) {
    context.apply(profileId, false);
    return memberships.findByOrganizationIdAndUserProfileId(organizationId, profileId).map(JpaOrganizationStore::toMembership);
  }

  @Override
  @Transactional
  public Organization update(UUID profileId, Organization organization, long expectedVersion, OrganizationAudit audit) {
    context.apply(profileId, false);
    OrganizationEntity entity = organizations.findById(organization.id()).orElseThrow(OrganizationNotFoundException::new);
    if (entity.version() != expectedVersion) {
      throw new OrganizationVersionConflictException();
    }
    entity.replace(
        organization.displayName().value(),
        organization.businessType().name(),
        organization.countryCode().value(),
        organization.defaultCurrency().value(),
        organization.updatedAt());
    try {
      organizations.saveAndFlush(entity);
      audits.saveAndFlush(toAudit(audit));
    } catch (ObjectOptimisticLockingFailureException conflict) {
      throw new OrganizationVersionConflictException();
    }
    return toOrganization(entity);
  }

  @Override
  @Transactional(readOnly = true)
  public List<BusinessUnit> listUnits(UUID profileId, UUID organizationId) {
    context.apply(profileId, false);
    if (organizations.findById(organizationId).isEmpty()) {
      throw new OrganizationNotFoundException();
    }
    return units.findByOrganizationIdOrderByCreatedAtAsc(organizationId).stream().map(JpaOrganizationStore::toUnit).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<BusinessUnit> findUnit(UUID profileId, UUID organizationId, UUID unitId) {
    context.apply(profileId, false);
    return units.findByIdAndOrganizationId(unitId, organizationId).map(JpaOrganizationStore::toUnit);
  }

  @Override
  public String insertUnit(
      UUID profileId, BusinessUnit unit, OrganizationAudit audit, String operation, String key, String requestHash) {
    try {
      String body = newTransaction.execute(status -> {
        context.apply(profileId, false);
        units.saveAndFlush(toNewUnit(unit));
        audits.saveAndFlush(toAudit(audit));
        String json = BusinessJson.unit(unit);
        idempotency.saveAndFlush(IdempotencyEntity.create(profileId, operation, key, requestHash, 201, json, unit.createdAt()));
        return json;
      });
      if (body == null) {
        throw new BusinessUnitNotFoundException();
      }
      return body;
    } catch (RuntimeException exception) {
      if (hasCause(exception, DataIntegrityViolationException.class)) {
        throw new IdempotencyRetryException();
      }
      throw exception;
    }
  }

  @Override
  @Transactional
  public BusinessUnit updateUnit(UUID profileId, BusinessUnit unit, long expectedVersion, OrganizationAudit audit) {
    context.apply(profileId, false);
    BusinessUnitEntity entity = units.findByIdAndOrganizationId(unit.id(), unit.organizationId())
        .orElseThrow(BusinessUnitNotFoundException::new);
    if (entity.version() != expectedVersion) {
      throw new OrganizationVersionConflictException();
    }
    entity.replace(unit.displayName().value(), unit.city(), unit.timeZone().id(), unit.updatedAt());
    try {
      units.saveAndFlush(entity);
      audits.saveAndFlush(toAudit(audit));
    } catch (ObjectOptimisticLockingFailureException conflict) {
      throw new OrganizationVersionConflictException();
    }
    return toUnit(entity);
  }

  private static boolean hasCause(Throwable exception, Class<? extends Throwable> type) {
    Throwable current = exception;
    while (current != null) {
      if (type.isInstance(current)) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  private static OrganizationEntity toNewOrganization(Organization organization, UUID createdByProfileId) {
    return OrganizationEntity.create(
        organization.id(),
        organization.displayName().value(),
        organization.businessType().name(),
        organization.status().name(),
        organization.countryCode().value(),
        organization.defaultCurrency().value(),
        createdByProfileId,
        organization.createdAt(),
        organization.updatedAt());
  }

  private static BusinessUnitEntity toNewUnit(BusinessUnit unit) {
    return BusinessUnitEntity.create(
        unit.id(),
        unit.organizationId(),
        unit.displayName().value(),
        unit.city(),
        unit.timeZone().id(),
        unit.status().name(),
        unit.createdAt(),
        unit.updatedAt());
  }

  private static MembershipEntity toNewMembership(Membership membership) {
    return MembershipEntity.create(
        membership.id(),
        membership.organizationId(),
        membership.userProfileId(),
        membership.role().name(),
        membership.status().name(),
        membership.createdAt(),
        membership.updatedAt(),
        membership.version());
  }

  private static OrganizationAuditEntity toAudit(OrganizationAudit audit) {
    return OrganizationAuditEntity.create(
        audit.id(),
        audit.organizationId(),
        audit.unitId(),
        audit.membershipId(),
        audit.eventType(),
        audit.actorProfileId(),
        audit.correlationId(),
        audit.changedFields(),
        audit.occurredAt());
  }

  private static Organization toOrganization(OrganizationEntity entity) {
    return Organization.restore(
        entity.id(),
        new OrganizationName(entity.displayName()),
        BusinessType.parse(entity.businessType()),
        OrganizationStatus.valueOf(entity.status()),
        new CountryCode(entity.countryCode()),
        new CurrencyCode(entity.defaultCurrency()),
        entity.createdAt(),
        entity.updatedAt(),
        entity.version());
  }

  private static BusinessUnit toUnit(BusinessUnitEntity entity) {
    return BusinessUnit.restore(
        entity.id(),
        entity.organizationId(),
        new BusinessUnitName(entity.displayName()),
        entity.city(),
        new BusinessTimeZone(entity.timeZone()),
        BusinessUnitStatus.valueOf(entity.status()),
        entity.createdAt(),
        entity.updatedAt(),
        entity.version());
  }

  static Membership toMembership(MembershipEntity entity) {
    return Membership.restore(
        entity.id(),
        entity.organizationId(),
        entity.userProfileId(),
        MembershipRole.valueOf(entity.role()),
        MembershipStatus.valueOf(entity.status()),
        entity.createdAt(),
        entity.updatedAt(),
        entity.version());
  }
}
