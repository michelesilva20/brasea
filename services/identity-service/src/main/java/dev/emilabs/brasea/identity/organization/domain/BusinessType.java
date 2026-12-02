package dev.emilabs.brasea.identity.organization.domain;

public enum BusinessType {
  RESTAURANT,
  BURGER_SHOP,
  PIZZERIA,
  CAFE,
  BAKERY,
  BAR,
  FOOD_TRUCK,
  DELIVERY_ONLY,
  OTHER;

  public static BusinessType parse(String value) {
    if (value == null || value.isBlank()) {
      throw new InvalidOrganizationException("O segmento da organização é obrigatório.");
    }
    try {
      return BusinessType.valueOf(value.trim());
    } catch (IllegalArgumentException exception) {
      throw new InvalidOrganizationException("O segmento da organização não é reconhecido.");
    }
  }
}
