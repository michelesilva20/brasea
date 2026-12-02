package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.List;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrganizationJpaRepository extends JpaRepository<OrganizationEntity, UUID> {

  List<OrganizationEntity> findAllByOrderByCreatedAtAsc();
}
