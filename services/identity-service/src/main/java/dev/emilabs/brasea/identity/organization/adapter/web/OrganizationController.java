package dev.emilabs.brasea.identity.organization.adapter.web;

import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.organization.application.BusinessJson;
import dev.emilabs.brasea.identity.organization.application.CreateOrganizationWithFirstUnit;
import dev.emilabs.brasea.identity.organization.application.GetAccessibleOrganization;
import dev.emilabs.brasea.identity.organization.application.ListAccessibleOrganizations;
import dev.emilabs.brasea.identity.organization.application.OnboardingCommand;
import dev.emilabs.brasea.identity.organization.application.UpdateOrganization;
import dev.emilabs.brasea.identity.organization.domain.InvalidOrganizationException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.InvalidProfileException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OrganizationController {

  private static final Set<String> ORGANIZATION_FIELDS = Set.of("displayName", "businessType", "countryCode", "defaultCurrency");

  private final GetCurrentUserProfile profiles;
  private final CreateOrganizationWithFirstUnit create;
  private final ListAccessibleOrganizations list;
  private final GetAccessibleOrganization get;
  private final UpdateOrganization update;

  OrganizationController(
      GetCurrentUserProfile profiles,
      CreateOrganizationWithFirstUnit create,
      ListAccessibleOrganizations list,
      GetAccessibleOrganization get,
      UpdateOrganization update) {
    this.profiles = profiles;
    this.create = create;
    this.list = list;
    this.get = get;
    this.update = update;
  }

  @PostMapping("/api/v1/identity/organizations")
  ResponseEntity<byte[]> onboard(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (body.size() != 2 || !(body.get("organization") instanceof Map<?, ?> organization) || !(body.get("firstUnit") instanceof Map<?, ?> unit)) {
      throw new InvalidOrganizationException("O onboarding aceita somente a organização e a primeira unidade.");
    }
    requireKeys(organization, ORGANIZATION_FIELDS);
    if (!unit.keySet().equals(Set.of("displayName", "timeZone")) && !unit.keySet().equals(Set.of("displayName", "city", "timeZone"))) {
      throw new InvalidOrganizationException("A primeira unidade aceita nome, cidade e fuso horário.");
    }
    UserProfile profile = profileOf(jwt);
    String json = create.execute(
        profile,
        new OnboardingCommand(
            text(organization, "displayName"),
            text(organization, "businessType"),
            text(organization, "countryCode"),
            text(organization, "defaultCurrency"),
            text(unit, "displayName"),
            unit.containsKey("city") ? optionalText(unit, "city") : null,
            text(unit, "timeZone")),
        idempotencyKey,
        correlation(request));
    return json(HttpStatus.CREATED, json, null);
  }

  @GetMapping("/api/v1/identity/organizations")
  ResponseEntity<byte[]> list(@AuthenticationPrincipal Jwt jwt) {
    return json(HttpStatus.OK, list.execute(profileOf(jwt)), null);
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}")
  ResponseEntity<byte[]> read(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
    var organization = get.execute(profileOf(jwt), organizationId);
    return json(HttpStatus.OK, BusinessJson.organization(organization), organization.version());
  }

  @PatchMapping("/api/v1/identity/organizations/{organizationId}")
  ResponseEntity<byte[]> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID organizationId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (ifMatch == null || ifMatch.isBlank()) {
      throw new MissingOrganizationVersionException();
    }
    if (body.isEmpty() || body.keySet().stream().anyMatch(key -> !ORGANIZATION_FIELDS.contains(key))) {
      throw new InvalidOrganizationException("A atualização aceita somente nome, segmento, país e moeda.");
    }
    var organization = update.execute(
        profileOf(jwt),
        organizationId,
        versionOf(ifMatch),
        optionalText(body, "displayName"),
        optionalText(body, "businessType"),
        optionalText(body, "countryCode"),
        optionalText(body, "defaultCurrency"),
        correlation(request));
    return json(HttpStatus.OK, BusinessJson.organization(organization), organization.version());
  }

  private UserProfile profileOf(Jwt jwt) {
    if (jwt.getSubject() == null || jwt.getIssuer() == null) {
      throw new InvalidProfileException("O principal autenticado não tem issuer e subject.");
    }
    return profiles.execute(new ExternalIdentity(jwt.getIssuer().toString(), jwt.getSubject()));
  }

  private static void requireKeys(Map<?, ?> body, Set<String> expected) {
    if (!body.keySet().equals(expected)) {
      throw new InvalidOrganizationException("A organização aceita somente nome, segmento, país e moeda.");
    }
  }

  private static String text(Map<?, ?> body, String key) {
    if (!(body.get(key) instanceof String value) || value.isBlank()) {
      throw new InvalidOrganizationException("O campo " + key + " é obrigatório.");
    }
    return value;
  }

  private static String optionalText(Map<?, ?> body, String key) {
    if (!body.containsKey(key) || body.get(key) == null) {
      return null;
    }
    if (!(body.get(key) instanceof String value)) {
      throw new InvalidOrganizationException("O campo " + key + " precisa ser texto.");
    }
    return value;
  }

  private static String correlation(HttpServletRequest request) {
    Object value = request.getAttribute(CorrelationIdFilter.HEADER);
    return value instanceof String text && !text.isBlank() ? text : "missing-correlation";
  }

  private static long versionOf(String ifMatch) {
    String value = ifMatch.trim();
    if (value.startsWith("W/")) {
      value = value.substring(2).trim();
    }
    if (value.startsWith("\"") && value.endsWith("\"") && value.length() >= 2) {
      value = value.substring(1, value.length() - 1);
    }
    try {
      return Long.parseLong(value);
    } catch (NumberFormatException exception) {
      throw new OrganizationVersionConflictException();
    }
  }

  static ResponseEntity<byte[]> json(HttpStatus status, String body, Long version) {
    ResponseEntity.BodyBuilder builder = ResponseEntity.status(status)
        .cacheControl(CacheControl.noStore())
        .contentType(MediaType.APPLICATION_JSON);
    if (version != null) {
      builder.eTag("\"" + version + "\"");
    }
    return builder.body(body.getBytes(StandardCharsets.UTF_8));
  }
}
