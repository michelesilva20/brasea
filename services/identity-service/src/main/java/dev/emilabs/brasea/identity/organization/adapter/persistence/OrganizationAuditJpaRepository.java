package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface OrganizationAuditJpaRepository extends JpaRepository<OrganizationAuditEntity, UUID> {}
