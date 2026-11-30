package dev.emilabs.brasea.identity.organization.adapter.web;

import static dev.emilabs.brasea.identity.organization.adapter.web.OrganizationController.json;

import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.membership.domain.InvalidMembershipException;
import dev.emilabs.brasea.identity.membership.domain.MembershipRole;
import dev.emilabs.brasea.identity.membership.domain.MembershipStatus;
import dev.emilabs.brasea.identity.organization.application.AssignOrganizationMember;
import dev.emilabs.brasea.identity.organization.application.ListOrganizationMembers;
import dev.emilabs.brasea.identity.organization.application.ResolveBusinessContext;
import dev.emilabs.brasea.identity.organization.application.UpdateOrganizationMember;
import dev.emilabs.brasea.identity.organization.domain.InvalidOrganizationException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationVersionConflictException;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.InvalidProfileException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.http.HttpStatus;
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
class MembershipController {

  private static final Set<String> ASSIGN_FIELDS = Set.of("userProfileId", "role", "unitIds");
  private static final Set<String> UPDATE_FIELDS = Set.of("role", "status", "unitIds");

  private final GetCurrentUserProfile profiles;
  private final ResolveBusinessContext context;
  private final ListOrganizationMembers members;
  private final AssignOrganizationMember assign;
  private final UpdateOrganizationMember update;

  MembershipController(
      GetCurrentUserProfile profiles,
      ResolveBusinessContext context,
      ListOrganizationMembers members,
      AssignOrganizationMember assign,
      UpdateOrganizationMember update) {
    this.profiles = profiles;
    this.context = context;
    this.members = members;
    this.assign = assign;
    this.update = update;
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/context")
  org.springframework.http.ResponseEntity<byte[]> organizationContext(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
    return json(HttpStatus.OK, context.execute(profileOf(jwt), organizationId, null), null);
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/units/{unitId}/context")
  org.springframework.http.ResponseEntity<byte[]> unitContext(
      @AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @PathVariable UUID unitId) {
    return json(HttpStatus.OK, context.execute(profileOf(jwt), organizationId, unitId), null);
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/members")
  org.springframework.http.ResponseEntity<byte[]> list(@AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId) {
    return json(HttpStatus.OK, members.list(profileOf(jwt), organizationId), null);
  }

  @GetMapping("/api/v1/identity/organizations/{organizationId}/members/{membershipId}")
  org.springframework.http.ResponseEntity<byte[]> get(
      @AuthenticationPrincipal Jwt jwt, @PathVariable UUID organizationId, @PathVariable UUID membershipId) {
    String body = members.get(profileOf(jwt), organizationId, membershipId);
    return json(HttpStatus.OK, body, versionOfBody(body));
  }

  @PostMapping("/api/v1/identity/organizations/{organizationId}/members")
  org.springframework.http.ResponseEntity<byte[]> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID organizationId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (!body.keySet().equals(ASSIGN_FIELDS)) {
      throw new InvalidMembershipException("A associação aceita somente o perfil, o papel e as unidades.");
    }
    String created = assign.execute(
        profileOf(jwt),
        organizationId,
        uuid(body.get("userProfileId")),
        subordinate(text(body.get("role"))),
        uuids(body.get("unitIds")),
        idempotencyKey,
        correlation(request));
    return json(HttpStatus.CREATED, created, versionOfBody(created));
  }

  @PatchMapping("/api/v1/identity/organizations/{organizationId}/members/{membershipId}")
  org.springframework.http.ResponseEntity<byte[]> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable UUID organizationId,
      @PathVariable UUID membershipId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (ifMatch == null || ifMatch.isBlank()) {
      throw new MissingOrganizationVersionException();
    }
    if (!body.keySet().equals(UPDATE_FIELDS)) {
      throw new InvalidMembershipException("A edição aceita somente papel, status e unidades.");
    }
    String saved = update.execute(
        profileOf(jwt),
        organizationId,
        membershipId,
        subordinate(text(body.get("role"))),
        status(text(body.get("status"))),
        uuids(body.get("unitIds")),
        version(ifMatch),
        correlation(request));
    return json(HttpStatus.OK, saved, versionOfBody(saved));
  }

  private UserProfile profileOf(Jwt jwt) {
    if (jwt.getSubject() == null || jwt.getIssuer() == null) {
      throw new InvalidProfileException("O principal autenticado não tem issuer e subject.");
    }
    return profiles.execute(new ExternalIdentity(jwt.getIssuer().toString(), jwt.getSubject()));
  }

  private static MembershipRole subordinate(String role) {
    MembershipRole parsed = MembershipRole.parse(role);
    if (!parsed.subordinate()) {
      throw new InvalidMembershipException("Este fluxo não atribui proprietário.");
    }
    return parsed;
  }

  private static MembershipStatus status(String value) {
    if ("ACTIVE".equals(value)) {
      return MembershipStatus.ACTIVE;
    }
    if ("SUSPENDED".equals(value)) {
      return MembershipStatus.SUSPENDED;
    }
    throw new InvalidMembershipException("O status aceito é ativo ou suspenso.");
  }

  private static String text(Object value) {
    if (!(value instanceof String text) || text.isBlank()) {
      throw new InvalidOrganizationException("Um campo obrigatório não é texto.");
    }
    return text;
  }

  private static UUID uuid(Object value) {
    try {
      return UUID.fromString(text(value));
    } catch (IllegalArgumentException exception) {
      throw new InvalidMembershipException("O identificador do perfil é inválido.");
    }
  }

  private static List<UUID> uuids(Object value) {
    if (!(value instanceof List<?> items) || items.isEmpty()) {
      throw new InvalidMembershipException("Informe ao menos uma unidade.");
    }
    return items.stream().map(MembershipController::uuid).toList();
  }

  private static String correlation(HttpServletRequest request) {
    Object value = request.getAttribute(CorrelationIdFilter.HEADER);
    return value instanceof String text && !text.isBlank() ? text : "missing-correlation";
  }

  private static long version(String ifMatch) {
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

  private static long versionOfBody(String body) {
    String marker = "\"version\":";
    int start = body.lastIndexOf(marker);
    return Long.parseLong(body.substring(start + marker.length()).replaceAll("[^0-9].*$", ""));
  }
}
