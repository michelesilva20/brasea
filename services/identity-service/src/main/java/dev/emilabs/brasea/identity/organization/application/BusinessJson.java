package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.RolePermissions;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import java.util.List;
import java.util.UUID;

public final class BusinessJson {

  private BusinessJson() {}

  public static String organization(Organization organization) {
    return "{"
        + "\"id\":" + quote(organization.id().toString())
        + ",\"displayName\":" + quote(organization.displayName().value())
        + ",\"businessType\":" + quote(organization.businessType().name())
        + ",\"status\":" + quote(organization.status().name())
        + ",\"countryCode\":" + quote(organization.countryCode().value())
        + ",\"defaultCurrency\":" + quote(organization.defaultCurrency().value())
        + ",\"createdAt\":" + quote(organization.createdAt().toString())
        + ",\"updatedAt\":" + quote(organization.updatedAt().toString())
        + ",\"version\":" + organization.version()
        + "}";
  }

  public static String unit(BusinessUnit unit) {
    return "{"
        + "\"id\":" + quote(unit.id().toString())
        + ",\"organizationId\":" + quote(unit.organizationId().toString())
        + ",\"displayName\":" + quote(unit.displayName().value())
        + ",\"city\":" + quote(unit.city())
        + ",\"timeZone\":" + quote(unit.timeZone().id())
        + ",\"status\":" + quote(unit.status().name())
        + ",\"createdAt\":" + quote(unit.createdAt().toString())
        + ",\"updatedAt\":" + quote(unit.updatedAt().toString())
        + ",\"version\":" + unit.version()
        + "}";
  }

  public static String member(Membership membership, String displayName, List<UUID> unitIds) {
    String units = unitIds.stream().map(id -> quote(id.toString())).reduce((left, right) -> left + "," + right).orElse("");
    return "{"
        + "\"id\":" + quote(membership.id().toString())
        + ",\"organizationId\":" + quote(membership.organizationId().toString())
        + ",\"profileId\":" + quote(membership.userProfileId().toString())
        + ",\"displayName\":" + quote(displayName)
        + ",\"role\":" + quote(membership.role().name())
        + ",\"status\":" + quote(membership.status().name())
        + ",\"scope\":" + quote(RolePermissions.scope(membership.role()).name())
        + ",\"unitIds\":[" + units + "]"
        + ",\"version\":" + membership.version()
        + "}";
  }

  public static String units(java.util.List<BusinessUnit> units) {
    String items = units.stream().map(BusinessJson::unit).reduce((left, right) -> left + "," + right).orElse("");
    return "[" + items + "]";
  }

  public static String onboarding(Organization organization, BusinessUnit unit, Membership membership) {
    return "{\"organization\":" + organization(organization)
        + ",\"firstUnit\":" + unit(unit)
        + ",\"membership\":{\"role\":" + quote(membership.role().name())
        + ",\"status\":" + quote(membership.status().name()) + "}}";
  }

  private static String quote(String value) {
    if (value == null) {
      return "null";
    }
    return "\""
        + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n").replace("\r", "\\r")
        + "\"";
  }
}
