package dev.emilabs.brasea.identity.organization.adapter.persistence;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitStatus;
import dev.emilabs.brasea.identity.membership.domain.BusinessPermission;
import dev.emilabs.brasea.identity.membership.domain.DuplicateMembershipException;
import dev.emilabs.brasea.identity.membership.domain.InvalidMembershipException;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.membership.domain.MembershipStatus;
import dev.emilabs.brasea.identity.membership.domain.RolePermissions;
import dev.emilabs.brasea.identity.organization.application.BusinessJson;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAccessDeniedException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAudit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationSuspendedException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProfileSuspendedException;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

@Repository
class JpaMembershipStore implements MembershipStore {

  private final MembershipJpaRepository memberships;
  private final UnitAssignmentJpaRepository assignments;
  private final BusinessUnitJpaRepository units;
  private final OrganizationJpaRepository organizations;
  private final OrganizationAuditJpaRepository audits;
  private final IdempotencyJpaRepository idempotency;
  private final TenantContext context;
  private final JdbcTemplate jdbc;
  private final TransactionTemplate newTransaction;

  JpaMembershipStore(
      MembershipJpaRepository memberships,
      UnitAssignmentJpaRepository assignments,
      BusinessUnitJpaRepository units,
      OrganizationJpaRepository organizations,
      OrganizationAuditJpaRepository audits,
      IdempotencyJpaRepository idempotency,
      TenantContext context,
      JdbcTemplate jdbc,
      org.springframework.transaction.PlatformTransactionManager transactions) {
    this.memberships = memberships;
    this.assignments = assignments;
    this.units = units;
    this.organizations = organizations;
    this.audits = audits;
    this.idempotency = idempotency;
    this.context = context;
    this.jdbc = jdbc;
    this.newTransaction = new TransactionTemplate(transactions);
    this.newTransaction.setPropagationBehavior(TransactionTemplate.PROPAGATION_REQUIRES_NEW);
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<String> findIdempotent(UUID actorId, String operation, String key, String requestHash) {
    context.apply(actorId, false);
    return idempotency.findByProfileIdAndOperationAndIdempotencyKey(actorId, operation, key).map(found -> {
      if (!found.requestHash().equals(requestHash)) {
        throw new dev.emilabs.brasea.identity.organization.domain.IdempotencyConflictException();
      }
      return found.responseBody();
    });
  }

  @Override
  @Transactional(readOnly = true)
  public Membership requireMembership(UUID actorId, UUID organizationId) {
    return loadActor(actorId, organizationId);
  }

  private Membership loadActor(UUID actorId, UUID organizationId) {
    context.apply(actorId, false);
    var organization = organizations.findById(organizationId).orElseThrow(OrganizationNotFoundException::new);
    if ("SUSPENDED".equals(organization.status())) {
      throw new OrganizationSuspendedException();
    }
    return memberships.findByOrganizationIdAndUserProfileId(organizationId, actorId)
        .map(JpaOrganizationStore::toMembership)
        .filter(membership -> membership.status().authorizes())
        .orElseThrow(OrganizationNotFoundException::new);
  }

  @Override
  @Transactional(readOnly = true)
  public List<UUID> visibleUnitIds(UUID actorId, UUID organizationId) {
    requireMembership(actorId, organizationId);
    return units.findByOrganizationIdOrderByCreatedAtAsc(organizationId).stream().map(BusinessUnitEntity::id).toList();
  }

  @Override
  public String assign(
      UUID actorId,
      Membership membership,
      List<UUID> unitIds,
      OrganizationAudit audit,
      String operation,
      String key,
      String requestHash) {
    try {
      String body = newTransaction.execute(status -> {
        Membership actor = loadActor(actorId, membership.organizationId());
        require(actor, BusinessPermission.MEMBERSHIP_ASSIGN);
        requireUnits(membership.organizationId(), unitIds);
        context.applyMemberAdmin(actorId, membership.organizationId());
        requireAssignableProfile(membership.userProfileId(), actorId);
        if (memberships.findByOrganizationIdAndUserProfileId(membership.organizationId(), membership.userProfileId()).isPresent()) {
          throw new DuplicateMembershipException();
        }
        memberships.saveAndFlush(MembershipEntity.create(
            membership.id(),
            membership.organizationId(),
            membership.userProfileId(),
            membership.role().name(),
            membership.status().name(),
            membership.createdAt(),
            membership.updatedAt(),
            membership.version()));
        unitIds.forEach(unitId -> assignments.save(UnitAssignmentEntity.create(
            membership.id(), membership.organizationId(), unitId, membership.createdAt())));
        assignments.flush();
        audits.saveAndFlush(OrganizationAuditEntity.create(
            audit.id(), audit.organizationId(), audit.unitId(), audit.membershipId(), audit.eventType(),
            audit.actorProfileId(), audit.correlationId(), audit.changedFields(), audit.occurredAt()));
        String json = BusinessJson.member(membership, displayName(membership.userProfileId()), unitIds);
        idempotency.saveAndFlush(IdempotencyEntity.create(
            actorId, operation, key, requestHash, 201, json, membership.createdAt()));
        return json;
      });
      if (body == null) {
        throw new OrganizationNotFoundException();
      }
      return body;
    } catch (RuntimeException exception) {
      if (causedBy(exception, DataIntegrityViolationException.class)) {
        throw new dev.emilabs.brasea.identity.organization.domain.IdempotencyRetryException();
      }
      throw exception;
    }
  }

  @Override
  @Transactional
  public Membership replace(
      UUID actorId,
      Membership current,
      Membership revised,
      List<UUID> currentUnits,
      List<UUID> nextUnits,
      OrganizationAudit audit) {
    Membership actor = loadActor(actorId, current.organizationId());
    boolean statusChange = revised.status() != current.status();
    boolean roleChange = revised.role() != current.role();
    boolean unitsChange = !currentUnits.equals(nextUnits);
    if (!roleChange && !statusChange && !unitsChange) {
      return current;
    }
    if (roleChange || unitsChange) {
      require(actor, BusinessPermission.MEMBERSHIP_UPDATE);
    }
    if (statusChange) {
      require(actor, BusinessPermission.MEMBERSHIP_SUSPEND);
    }
    requireUnits(current.organizationId(), nextUnits);
    context.applyMemberAdmin(actorId, current.organizationId());
    MembershipEntity entity = memberships.findByIdAndOrganizationId(current.id(), current.organizationId())
        .orElseThrow(OrganizationNotFoundException::new);
    if (entity.version() != current.version()) {
      throw new OrganizationVersionConflictException();
    }
    entity.replace(revised.role().name(), revised.status().name(), revised.updatedAt(), revised.version());
    memberships.saveAndFlush(entity);
    if (unitsChange) {
      assignments.deleteAll(assignments.findByMembershipId(current.id()));
      assignments.flush();
      nextUnits.forEach(unitId -> assignments.save(UnitAssignmentEntity.create(
          current.id(), current.organizationId(), unitId, revised.updatedAt())));
      assignments.flush();
    }
    if (audit != null) {
      audits.saveAndFlush(OrganizationAuditEntity.create(
          audit.id(), audit.organizationId(), audit.unitId(), audit.membershipId(), audit.eventType(),
          audit.actorProfileId(), audit.correlationId(), audit.changedFields(), audit.occurredAt()));
    }
    return JpaOrganizationStore.toMembership(entity);
  }

  @Override
  @Transactional(readOnly = true)
  public List<MemberRecord> list(UUID actorId, UUID organizationId) {
    Membership actor = loadActor(actorId, organizationId);
    require(actor, BusinessPermission.MEMBERSHIP_READ);
    context.applyMemberReader(actorId, organizationId);
    return memberships.findByOrganizationIdOrderByCreatedAtAsc(organizationId).stream().map(this::record).toList();
  }

  @Override
  @Transactional(readOnly = true)
  public Optional<MemberRecord> find(UUID actorId, UUID organizationId, UUID membershipId) {
    Membership actor = loadActor(actorId, organizationId);
    require(actor, BusinessPermission.MEMBERSHIP_READ);
    context.applyMemberReader(actorId, organizationId);
    return memberships.findByIdAndOrganizationId(membershipId, organizationId).map(this::record);
  }

  private MemberRecord record(MembershipEntity entity) {
    Membership membership = JpaOrganizationStore.toMembership(entity);
    List<UUID> unitIds = assignments.findByMembershipId(membership.id()).stream().map(UnitAssignmentEntity::businessUnitId).sorted().toList();
    return new MemberRecord(membership, displayName(membership.userProfileId()), unitIds);
  }

  private void require(Membership actor, BusinessPermission permission) {
    if (!RolePermissions.allows(actor.role(), actor.status(), permission)) {
      throw new OrganizationAccessDeniedException();
    }
  }

  private void requireUnits(UUID organizationId, List<UUID> unitIds) {
    if (unitIds.isEmpty()) {
      throw new InvalidMembershipException("O vínculo subordinado precisa de ao menos uma unidade.");
    }
    for (UUID unitId : unitIds) {
      var unit = units.findByIdAndOrganizationId(unitId, organizationId).orElseThrow(OrganizationNotFoundException::new);
      if (!BusinessUnitStatus.ACTIVE.name().equals(unit.status())) {
        throw new OrganizationAccessDeniedException();
      }
    }
  }

  private void requireAssignableProfile(UUID profileId, UUID actorId) {
    if (profileId.equals(actorId)) {
      throw new OrganizationAccessDeniedException();
    }
    List<String> status = jdbc.query(
        "select status from identity.user_profiles where id = cast(? as uuid)",
        (result, row) -> result.getString(1),
        profileId.toString());
    if (status.isEmpty()) {
      throw new ProfileNotFoundException();
    }
    if (!"ACTIVE".equals(status.getFirst())) {
      throw new ProfileSuspendedException();
    }
  }

  private String displayName(UUID profileId) {
    List<String> names = jdbc.query(
        "select display_name from identity.user_profiles where id = cast(? as uuid)",
        (result, row) -> result.getString(1),
        profileId.toString());
    return names.isEmpty() ? "" : names.getFirst();
  }

  private static boolean causedBy(Throwable exception, Class<? extends Throwable> type) {
    Throwable current = exception;
    while (current != null) {
      if (type.isInstance(current)) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }
}
