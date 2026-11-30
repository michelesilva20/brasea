package dev.emilabs.brasea.identity.profile.adapter.persistence;

import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface ProfileAuditJpaRepository extends JpaRepository<ProfileAuditEntity, UUID> {}
