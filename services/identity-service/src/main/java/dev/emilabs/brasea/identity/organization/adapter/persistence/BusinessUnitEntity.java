package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "business_units")
class BusinessUnitEntity {

  @Id
  private UUID id;

  @Column(name = "organization_id", nullable = false, updatable = false)
  private UUID organizationId;

  @Column(name = "display_name", nullable = false, length = 80)
  private String displayName;

  @Column(length = 80)
  private String city;

  @Column(name = "time_zone", nullable = false, length = 64)
  private String timeZone;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version
  @Column(nullable = false)
  private long version;

  protected BusinessUnitEntity() {}

  UUID id() {
    return id;
  }

  UUID organizationId() {
    return organizationId;
  }

  String displayName() {
    return displayName;
  }

  String city() {
    return city;
  }

  String timeZone() {
    return timeZone;
  }

  String status() {
    return status;
  }

  Instant createdAt() {
    return createdAt;
  }

  Instant updatedAt() {
    return updatedAt;
  }

  long version() {
    return version;
  }

  void replace(String displayName, String city, String timeZone, Instant updatedAt) {
    this.displayName = displayName;
    this.city = city;
    this.timeZone = timeZone;
    this.updatedAt = updatedAt;
  }

  static BusinessUnitEntity create(
      UUID id,
      UUID organizationId,
      String displayName,
      String city,
      String timeZone,
      String status,
      Instant createdAt,
      Instant updatedAt) {
    BusinessUnitEntity entity = new BusinessUnitEntity();
    entity.id = id;
    entity.organizationId = organizationId;
    entity.displayName = displayName;
    entity.city = city;
    entity.timeZone = timeZone;
    entity.status = status;
    entity.createdAt = createdAt;
    entity.updatedAt = updatedAt;
    entity.version = 0;
    return entity;
  }
}
