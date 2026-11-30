package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface BusinessUnitJpaRepository extends JpaRepository<BusinessUnitEntity, UUID> {

  List<BusinessUnitEntity> findByOrganizationIdOrderByCreatedAtAsc(UUID organizationId);

  Optional<BusinessUnitEntity> findByIdAndOrganizationId(UUID id, UUID organizationId);
}
