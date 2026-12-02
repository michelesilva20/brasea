package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface MembershipJpaRepository extends JpaRepository<MembershipEntity, UUID> {

  Optional<MembershipEntity> findByOrganizationIdAndUserProfileId(UUID organizationId, UUID userProfileId);

  List<MembershipEntity> findByOrganizationIdOrderByCreatedAtAsc(UUID organizationId);

  Optional<MembershipEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
