package dev.emilabs.brasea.identity.profile.adapter.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface UserProfileJpaRepository extends JpaRepository<UserProfileEntity, UUID> {

  Optional<UserProfileEntity> findByExternalIssuerAndExternalSubject(String issuer, String subject);
}
