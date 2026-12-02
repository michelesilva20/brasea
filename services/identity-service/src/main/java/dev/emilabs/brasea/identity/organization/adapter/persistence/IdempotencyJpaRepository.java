package dev.emilabs.brasea.identity.organization.adapter.persistence;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;

interface IdempotencyJpaRepository extends JpaRepository<IdempotencyEntity, UUID> {

  Optional<IdempotencyEntity> findByProfileIdAndOperationAndIdempotencyKey(UUID profileId, String operation, String idempotencyKey);
}
