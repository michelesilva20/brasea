package dev.emilabs.brasea.identity.organization.domain;

import java.time.Instant;
import java.util.UUID;

public final class Organization {

  private final UUID id;
  private final OrganizationName displayName;
  private final BusinessType businessType;
  private final OrganizationStatus status;
  private final CountryCode countryCode;
  private final CurrencyCode defaultCurrency;
  private final Instant createdAt;
  private final Instant updatedAt;
  private final long version;

  private Organization(
      UUID id,
      OrganizationName displayName,
      BusinessType businessType,
      OrganizationStatus status,
      CountryCode countryCode,
      CurrencyCode defaultCurrency,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    if (id == null || displayName == null || businessType == null || status == null
        || countryCode == null || defaultCurrency == null || createdAt == null || updatedAt == null || version < 0) {
      throw new InvalidOrganizationException("A organização precisa de identidade, nome, segmento, país e moeda.");
    }
    this.id = id;
    this.displayName = displayName;
    this.businessType = businessType;
    this.status = status;
    this.countryCode = countryCode;
    this.defaultCurrency = defaultCurrency;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static Organization open(
      UUID id,
      OrganizationName displayName,
      BusinessType businessType,
      CountryCode countryCode,
      CurrencyCode defaultCurrency,
      Instant now) {
    return new Organization(id, displayName, businessType, OrganizationStatus.ACTIVE, countryCode, defaultCurrency, now, now, 0);
  }

  public static Organization restore(
      UUID id,
      OrganizationName displayName,
      BusinessType businessType,
      OrganizationStatus status,
      CountryCode countryCode,
      CurrencyCode defaultCurrency,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    return new Organization(id, displayName, businessType, status, countryCode, defaultCurrency, createdAt, updatedAt, version);
  }

  public Organization revise(
      OrganizationName displayName,
      BusinessType businessType,
      CountryCode countryCode,
      CurrencyCode defaultCurrency,
      Instant now) {
    requireActive();
    if (this.displayName.equals(displayName)
        && this.businessType == businessType
        && this.countryCode.equals(countryCode)
        && this.defaultCurrency.equals(defaultCurrency)) {
      return this;
    }
    return new Organization(id, displayName, businessType, status, countryCode, defaultCurrency, createdAt, now, version);
  }

  public void requireActive() {
    if (status != OrganizationStatus.ACTIVE) {
      throw new OrganizationSuspendedException();
    }
  }

  public UUID id() {
    return id;
  }

  public OrganizationName displayName() {
    return displayName;
  }

  public BusinessType businessType() {
    return businessType;
  }

  public OrganizationStatus status() {
    return status;
  }

  public CountryCode countryCode() {
    return countryCode;
  }

  public CurrencyCode defaultCurrency() {
    return defaultCurrency;
  }

  public Instant createdAt() {
    return createdAt;
  }

  public Instant updatedAt() {
    return updatedAt;
  }

  public long version() {
    return version;
  }
}
