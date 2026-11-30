package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface UnitAssignmentJpaRepository extends JpaRepository<UnitAssignmentEntity, UnitAssignmentEntity.Key> {

  List<UnitAssignmentEntity> findByMembershipId(UUID membershipId);
}
