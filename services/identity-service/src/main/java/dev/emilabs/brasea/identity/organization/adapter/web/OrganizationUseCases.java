package dev.emilabs.brasea.identity.organization.adapter.web;

import dev.emilabs.brasea.identity.organization.application.CreateBusinessUnit;
import dev.emilabs.brasea.identity.organization.application.CreateOrganizationWithFirstUnit;
import dev.emilabs.brasea.identity.organization.application.GetAccessibleBusinessUnit;
import dev.emilabs.brasea.identity.organization.application.GetAccessibleOrganization;
import dev.emilabs.brasea.identity.organization.application.ListAccessibleBusinessUnits;
import dev.emilabs.brasea.identity.organization.application.ListAccessibleOrganizations;
import dev.emilabs.brasea.identity.organization.application.AssignOrganizationMember;
import dev.emilabs.brasea.identity.organization.application.ListOrganizationMembers;
import dev.emilabs.brasea.identity.organization.application.DecideBusinessAuthorization;
import dev.emilabs.brasea.identity.organization.application.ResolveBusinessContext;
import dev.emilabs.brasea.identity.organization.application.UpdateBusinessUnit;
import dev.emilabs.brasea.identity.organization.application.UpdateOrganization;
import dev.emilabs.brasea.identity.organization.application.UpdateOrganizationMember;
import dev.emilabs.brasea.identity.organization.application.port.MembershipStore;
import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import java.time.Clock;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
class OrganizationUseCases {

  @Bean
  CreateOrganizationWithFirstUnit createOrganizationWithFirstUnit(
      OrganizationStore store,
      Clock profileClock,
      @Value("${brasea.identity.organization-creation-enabled:false}") boolean enabled) {
    return new CreateOrganizationWithFirstUnit(store, profileClock, enabled);
  }

  @Bean
  ListAccessibleOrganizations listAccessibleOrganizations(OrganizationStore store) {
    return new ListAccessibleOrganizations(store);
  }

  @Bean
  GetAccessibleOrganization getAccessibleOrganization(OrganizationStore store) {
    return new GetAccessibleOrganization(store);
  }

  @Bean
  UpdateOrganization updateOrganization(OrganizationStore store, Clock profileClock) {
    return new UpdateOrganization(store, profileClock);
  }

  @Bean
  ListAccessibleBusinessUnits listAccessibleBusinessUnits(OrganizationStore store) {
    return new ListAccessibleBusinessUnits(store);
  }

  @Bean
  GetAccessibleBusinessUnit getAccessibleBusinessUnit(OrganizationStore store) {
    return new GetAccessibleBusinessUnit(store);
  }

  @Bean
  CreateBusinessUnit createBusinessUnit(OrganizationStore store, Clock profileClock) {
    return new CreateBusinessUnit(store, profileClock);
  }

  @Bean
  UpdateBusinessUnit updateBusinessUnit(OrganizationStore store, Clock profileClock) {
    return new UpdateBusinessUnit(store, profileClock);
  }

  @Bean
  ResolveBusinessContext resolveBusinessContext(MembershipStore memberships) {
    return new ResolveBusinessContext(memberships);
  }

  @Bean
  DecideBusinessAuthorization decideBusinessAuthorization(MembershipStore memberships) {
    return new DecideBusinessAuthorization(memberships);
  }

  @Bean
  ListOrganizationMembers listOrganizationMembers(MembershipStore memberships) {
    return new ListOrganizationMembers(memberships);
  }

  @Bean
  AssignOrganizationMember assignOrganizationMember(
      MembershipStore memberships,
      Clock profileClock,
      @Value("${brasea.identity.membership-assignment-enabled:false}") boolean enabled) {
    return new AssignOrganizationMember(memberships, profileClock, enabled);
  }

  @Bean
  UpdateOrganizationMember updateOrganizationMember(MembershipStore memberships, Clock profileClock) {
    return new UpdateOrganizationMember(memberships, profileClock);
  }
}
