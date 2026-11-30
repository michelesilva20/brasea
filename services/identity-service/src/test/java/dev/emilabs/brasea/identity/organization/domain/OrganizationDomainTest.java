package dev.emilabs.brasea.identity.organization.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import dev.emilabs.brasea.identity.businessunit.domain.BusinessTimeZone;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnit;
import dev.emilabs.brasea.identity.businessunit.domain.BusinessUnitName;
import dev.emilabs.brasea.identity.businessunit.domain.InvalidBusinessUnitException;
import dev.emilabs.brasea.identity.membership.domain.InvalidMembershipException;
import dev.emilabs.brasea.identity.membership.domain.Membership;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class OrganizationDomainTest {

  private final Instant now = Instant.parse("2026-11-30T15:00:00Z");

  @Test
  void acceptsAValidOrganizationAndRejectsInvalidIdentity() {
    Organization organization = Organization.open(
        UUID.randomUUID(), new OrganizationName("  Casa   Nova "), BusinessType.parse("CAFE"), new CountryCode("br"), new CurrencyCode("brl"), now);
    assertThat(organization.displayName().value()).isEqualTo("Casa Nova");
    assertThat(organization.countryCode().value()).isEqualTo("BR");
    assertThat(organization.defaultCurrency().value()).isEqualTo("BRL");
    assertThat(organization.status().name()).isEqualTo("ACTIVE");
    assertThatThrownBy(() -> new OrganizationName(" A ")).isInstanceOf(InvalidOrganizationException.class);
    assertThatThrownBy(() -> BusinessType.parse("HOTEL")).isInstanceOf(InvalidOrganizationException.class);
    assertThatThrownBy(() -> new CountryCode("Brasil")).isInstanceOf(InvalidOrganizationException.class);
    assertThatThrownBy(() -> new CurrencyCode("REAL")).isInstanceOf(InvalidOrganizationException.class);
    assertThatThrownBy(() -> Organization.open(null, organization.displayName(), organization.businessType(), organization.countryCode(), organization.defaultCurrency(), now))
        .isInstanceOf(InvalidOrganizationException.class);
  }

  @Test
  void keepsTheUnitInsideTheOrganizationAndRejectsAFixedOffset() {
    UUID organizationId = UUID.randomUUID();
    BusinessUnit unit = BusinessUnit.open(
        UUID.randomUUID(), organizationId, new BusinessUnitName("Unidade Centro"), "  Campinas ", new BusinessTimeZone("America/Sao_Paulo"), now);
    assertThat(unit.city()).isEqualTo("Campinas");
    assertThat(unit.timeZone().id()).isEqualTo("America/Sao_Paulo");
    BusinessUnit same = unit.revise(unit.displayName(), unit.city(), unit.timeZone(), now.plusSeconds(5));
    assertThat(same).isSameAs(unit);
    BusinessUnit renamed = unit.revise(new BusinessUnitName("Unidade Norte"), unit.city(), unit.timeZone(), now.plusSeconds(5));
    assertThat(renamed.organizationId()).isEqualTo(organizationId);
    assertThat(renamed).isNotSameAs(unit);
    assertThatThrownBy(() -> new BusinessTimeZone("+03:00")).isInstanceOf(InvalidBusinessUnitException.class);
    assertThatThrownBy(() -> new BusinessTimeZone("Marte/Base")).isInstanceOf(InvalidBusinessUnitException.class);
  }

  @Test
  void ownerMembershipRequiresBothSidesAndDoesNotChangeOnAnEqualOrganizationRevision() {
    UUID organizationId = UUID.randomUUID();
    UUID profileId = UUID.randomUUID();
    Membership membership = Membership.owner(UUID.randomUUID(), organizationId, profileId, now);
    assertThat(membership.activeOwner()).isTrue();
    assertThat(membership.role()).isEqualTo(MembershipRole.OWNER);
    assertThatThrownBy(() -> Membership.owner(null, organizationId, profileId, now)).isInstanceOf(InvalidMembershipException.class);
    Organization organization = Organization.open(
        organizationId, new OrganizationName("Casa Nova"), BusinessType.CAFE, new CountryCode("BR"), new CurrencyCode("BRL"), now);
    assertThat(organization.revise(organization.displayName(), organization.businessType(), organization.countryCode(), organization.defaultCurrency(), now.plusSeconds(3)))
        .isSameAs(organization);
  }
}
