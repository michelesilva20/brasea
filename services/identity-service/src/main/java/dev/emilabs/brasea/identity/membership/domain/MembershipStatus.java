package dev.emilabs.brasea.identity.membership.domain;

public enum MembershipStatus {
  ACTIVE,
  INACTIVE,
  SUSPENDED;

  public boolean authorizes() {
    return this == ACTIVE;
  }
}
