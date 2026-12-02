package dev.emilabs.brasea.identity.businessunit.domain;

import java.time.Instant;
import java.util.UUID;

public final class BusinessUnit {

  private final UUID id;
  private final UUID organizationId;
  private final BusinessUnitName displayName;
  private final String city;
  private final BusinessTimeZone timeZone;
  private final BusinessUnitStatus status;
  private final Instant createdAt;
  private final Instant updatedAt;
  private final long version;

  private BusinessUnit(
      UUID id,
      UUID organizationId,
      BusinessUnitName displayName,
      String city,
      BusinessTimeZone timeZone,
      BusinessUnitStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    if (id == null || organizationId == null || displayName == null || timeZone == null
        || status == null || createdAt == null || updatedAt == null || version < 0) {
      throw new InvalidBusinessUnitException("A unidade precisa de organização, nome e fuso horário.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.displayName = displayName;
    this.city = city;
    this.timeZone = timeZone;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static BusinessUnit open(
      UUID id, UUID organizationId, BusinessUnitName displayName, String city, BusinessTimeZone timeZone, Instant now) {
    return new BusinessUnit(id, organizationId, displayName, normalizeCity(city), timeZone, BusinessUnitStatus.ACTIVE, now, now, 0);
  }

  public static BusinessUnit restore(
      UUID id,
      UUID organizationId,
      BusinessUnitName displayName,
      String city,
      BusinessTimeZone timeZone,
      BusinessUnitStatus status,
      Instant createdAt,
      Instant updatedAt,
      long version) {
    return new BusinessUnit(id, organizationId, displayName, city, timeZone, status, createdAt, updatedAt, version);
  }

  public BusinessUnit revise(BusinessUnitName displayName, String city, BusinessTimeZone timeZone, Instant now) {
    requireActive();
    String nextCity = normalizeCity(city);
    if (this.displayName.equals(displayName) && java.util.Objects.equals(this.city, nextCity) && this.timeZone.equals(timeZone)) {
      return this;
    }
    return new BusinessUnit(id, organizationId, displayName, nextCity, timeZone, status, createdAt, now, version);
  }

  public void requireActive() {
    if (status != BusinessUnitStatus.ACTIVE) {
      throw new BusinessUnitSuspendedException();
    }
  }

  public static String normalizeCity(String city) {
    if (city == null || city.isBlank()) {
      return null;
    }
    String value = city.trim().replaceAll("\\s+", " ");
    if (value.length() < 2 || value.length() > 80 || value.chars().anyMatch(ch -> ch < 32)) {
      throw new InvalidBusinessUnitException("A cidade, quando informada, precisa ter entre 2 e 80 caracteres.");
    }
    return value;
  }

  public UUID id() {
    return id;
  }

  public UUID organizationId() {
    return organizationId;
  }

  public BusinessUnitName displayName() {
    return displayName;
  }

  public String city() {
    return city;
  }

  public BusinessTimeZone timeZone() {
    return timeZone;
  }

  public BusinessUnitStatus status() {
    return status;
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
