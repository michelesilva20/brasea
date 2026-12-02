package dev.emilabs.brasea.identity.membership.domain;

public enum MembershipRole {
  OWNER,
  MANAGER,
  CASHIER,
  KITCHEN;

  public boolean subordinate() {
    return this != OWNER;
  }

  public static MembershipRole parse(String value) {
    if (value == null) {
      throw new InvalidMembershipException("O papel é obrigatório.");
    }
    try {
      return MembershipRole.valueOf(value);
    } catch (IllegalArgumentException exception) {
      throw new InvalidMembershipException("O papel informado não existe.");
    }
  }
}
