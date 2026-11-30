package dev.emilabs.brasea.identity.organization.adapter.web;

import static dev.emilabs.brasea.identity.organization.adapter.web.OrganizationController.json;

import dev.emilabs.brasea.identity.businessunit.domain.InvalidBusinessUnitException;
import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.organization.application.BusinessJson;
import dev.emilabs.brasea.identity.organization.application.CreateBusinessUnit;
import dev.emilabs.brasea.identity.organization.application.GetAccessibleBusinessUnit;
import dev.emilabs.brasea.identity.organization.application.ListAccessibleBusinessUnits;
import dev.emilabs.brasea.identity.organization.application.UpdateBusinessUnit;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.InvalidProfileException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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
class BusinessUnitController {

  private static final Set<String> UNIT_FIELDS = Set.of("displayName", "city", "timeZone");

  private final GetCurrentUserProfile profiles;
  private final ListAccessibleBusinessUnits list;
  private final GetAccessibleBusinessUnit get;
  private final CreateBusinessUnit create;
  private final UpdateBusinessUnit update;

  BusinessUnitController(
      GetCurrentUserProfile profiles,
      ListAccessibleBusinessUnits list,
      GetAccessibleBusinessUnit get,
      CreateBusinessUnit create,
      UpdateBusinessUnit update) {
    this.profiles = profiles;
    this.list = list;
    this.get = get;
    this.create = create;
    this.update = update;
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/units")
  ResponseEntity<byte[]> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
    return json(HttpStatus.OK, list.execute(profileOf(jwt), organizationId), null);
  }

  @PostMapping("/api/v1/identity/organizations/{organizationId}/units")
  ResponseEntity<byte[]> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID organizationId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (!body.keySet().equals(Set.of("displayName", "timeZone")) && !body.keySet().equals(UNIT_FIELDS)) {
      throw new InvalidBusinessUnitException("A unidade aceita somente nome, cidade e fuso horário.");
    }
    String json = create.execute(
        profileOf(jwt),
        organizationId,
        text(body, "displayName"),
        body.containsKey("city") ? optionalText(body, "city") : null,
        text(body, "timeZone"),
        idempotencyKey,
        correlation(request));
    return json(HttpStatus.CREATED, json, null);
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/units/{unitId}")
  ResponseEntity<byte[]> read(
      @AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @PathVariable UUID unitId) {
    var unit = get.execute(profileOf(jwt), organizationId, unitId);
    return json(HttpStatus.OK, BusinessJson.unit(unit), unit.version());
  }

  @PatchMapping("/api/v1/identity/organizations/{organizationId}/units/{unitId}")
  ResponseEntity<byte[]> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID organizationId,
      @PathVariable UUID unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (ifMatch == null || ifMatch.isBlank()) {
      throw new MissingOrganizationVersionException();
    }
    if (body.isEmpty() || body.keySet().stream().anyMatch(key -> !UNIT_FIELDS.contains(key))) {
      throw new InvalidBusinessUnitException("A atualização aceita somente nome, cidade e fuso horário.");
    }
    var unit = update.execute(
        profileOf(jwt),
        organizationId,
        unitId,
        versionOf(ifMatch),
        optionalText(body, "displayName"),
        optionalText(body, "city"),
        body.containsKey("city"),
        optionalText(body, "timeZone"),
        correlation(request));
    return json(HttpStatus.OK, BusinessJson.unit(unit), unit.version());
  }

  private UserProfile profileOf(Jwt jwt) {
    if (jwt.getSubject() == null || jwt.getIssuer() == null) {
      throw new InvalidProfileException("O principal autenticado não tem issuer e subject.");
    }
    return profiles.execute(new ExternalIdentity(jwt.getIssuer().toString(), jwt.getSubject()));
  }

  private static String text(Map<String, Object> body, String key) {
    if (!(body.get(key) instanceof String value) || value.isBlank()) {
      throw new InvalidBusinessUnitException("O campo " + key + " é obrigatório.");
    }
    return value;
  }

  private static String optionalText(Map<String, Object> body, String key) {
    if (!body.containsKey(key) || body.get(key) == null) {
      return null;
    }
    if (!(body.get(key) instanceof String value)) {
      throw new InvalidBusinessUnitException("O campo " + key + " precisa ser texto.");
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
}
