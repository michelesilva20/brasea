package dev.emilabs.brasea.identity.organization.adapter.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(schema = "identity", name = "organizations")
class OrganizationEntity {

  @Id
  private UUID id;

  @Column(name = "display_name", nullable = false, length = 80)
  private String displayName;

  @Column(name = "business_type", nullable = false, length = 32)
  private String businessType;

  @Column(nullable = false, length = 16)
  private String status;

  @Column(name = "country_code", nullable = false, length = 2)
  private String countryCode;

  @Column(name = "created_by_profile_id", nullable = false, updatable = false)
  private UUID createdByProfileId;

  @Column(name = "default_currency", nullable = false, length = 3)
  private String defaultCurrency;

  @Column(name = "created_at", nullable = false, updatable = false)
  private Instant createdAt;

  @Column(name = "updated_at", nullable = false)
  private Instant updatedAt;

  @Version
  @Column(nullable = false)
  private long version;

  protected OrganizationEntity() {}

  UUID id() {
    return id;
  }

  String displayName() {
    return displayName;
  }

  String businessType() {
    return businessType;
  }

  String status() {
    return status;
  }

  String countryCode() {
    return countryCode;
  }

  String defaultCurrency() {
    return defaultCurrency;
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

  void replace(String displayName, String businessType, String countryCode, String defaultCurrency, Instant updatedAt) {
    this.displayName = displayName;
    this.businessType = businessType;
    this.countryCode = countryCode;
    this.defaultCurrency = defaultCurrency;
    this.updatedAt = updatedAt;
  }

  static OrganizationEntity create(
      UUID id,
      String displayName,
      String businessType,
      String status,
      String countryCode,
      String defaultCurrency,
      UUID createdByProfileId,
      Instant createdAt,
      Instant updatedAt) {
    OrganizationEntity entity = new OrganizationEntity();
    entity.id = id;
    entity.displayName = displayName;
    entity.businessType = businessType;
    entity.status = status;
    entity.countryCode = countryCode;
    entity.defaultCurrency = defaultCurrency;
    entity.createdByProfileId = createdByProfileId;
    entity.createdAt = createdAt;
    entity.updatedAt = updatedAt;
    entity.version = 0;
    return entity;
  }
}
