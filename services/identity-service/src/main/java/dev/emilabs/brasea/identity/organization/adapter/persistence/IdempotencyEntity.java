package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "idempotency_records")
class IdempotencyEntity {

  @Id
  private UUID id;

  @Column(name = "profile_id", nullable = false, updatable = false)
  private UUID profileId;

  @Column(nullable = false, updatable = false, length = 64)
  private String operation;

  @Column(name = "idempotency_key", nullable = false, updatable = false, length = 80)
  private String idempotencyKey;

  @Column(name = "request_hash", nullable = false, updatable = false, length = 64)
  private String requestHash;

  @Column(name = "http_status", nullable = false, updatable = false)
  private int httpStatus;

  @Column(name = "response_body", nullable = false, updatable = false, columnDefinition = "text")
  private String responseBody;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  protected IdempotencyEntity() {}

  String requestHash() {
    return requestHash;
  }

  String responseBody() {
    return responseBody;
  }

  static IdempotencyEntity create(
      UUID profileId, String operation, String key, String requestHash, int httpStatus, String responseBody, Instant createdAt) {
    IdempotencyEntity entity = new IdempotencyEntity();
    entity.id = UUID.randomUUID();
    entity.profileId = profileId;
    entity.operation = operation;
    entity.idempotencyKey = key;
    entity.requestHash = requestHash;
    entity.httpStatus = httpStatus;
    entity.responseBody = responseBody;
    entity.createdAt = createdAt;
    return entity;
  }
}
