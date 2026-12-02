package dev.emilabs.brasea.identity.organization.application;

import dev.emilabs.brasea.identity.organization.application.port.OrganizationStore;
import dev.emilabs.brasea.identity.organization.domain.Organization;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAccessDeniedException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProfileStatus;
import dev.emilabs.brasea.identity.profile.domain.ProfileSuspendedException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import java.util.UUID;

final class OrganizationAccess {

  private OrganizationAccess() {}

  static void requireActiveProfile(UserProfile profile) {
    if (profile.status() != ProfileStatus.ACTIVE) {
      throw new ProfileSuspendedException();
    }
  }

  static Organization requireOwner(OrganizationStore store, UserProfile profile, UUID organizationId) {
    requireActiveProfile(profile);
    Organization organization = store.find(profile.id(), organizationId).orElseThrow(OrganizationNotFoundException::new);
    var membership = store.findMembership(profile.id(), organizationId).orElseThrow(OrganizationNotFoundException::new);
    if (!membership.activeOwner()) {
      throw new OrganizationAccessDeniedException();
    }
    return organization;
  }
}
