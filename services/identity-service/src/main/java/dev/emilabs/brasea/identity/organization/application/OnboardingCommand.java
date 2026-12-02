package dev.emilabs.brasea.identity.organization.application;

public record OnboardingCommand(
    String organizationName,
    String businessType,
    String countryCode,
    String defaultCurrency,
    String unitName,
    String city,
    String timeZone) {}
