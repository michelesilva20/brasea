package dev.emilabs.brasea.identity.organization.adapter.web;

import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.organization.application.DecideBusinessAuthorization;
import dev.emilabs.brasea.identity.organization.application.InvalidAuthorizationDecisionException;
import dev.emilabs.brasea.identity.organization.domain.OrganizationAccessDeniedException;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.InvalidProfileException;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class InternalAuthorizationController {

  static final String ACTOR_HEADER = "Brasea-Actor-Token";

  private final DecideBusinessAuthorization decisions;
  private final GetCurrentUserProfile profiles;
  private final JwtDecoder jwtDecoder;
  private final String serviceClientId;
  private final String requiredScope;

  InternalAuthorizationController(
      DecideBusinessAuthorization decisions,
      GetCurrentUserProfile profiles,
      JwtDecoder jwtDecoder,
      @Value("${brasea.identity.internal-client-id:brasea-operations}") String serviceClientId,
      @Value("${brasea.identity.internal-authorization-scope:authorization.decide}") String requiredScope) {
    this.decisions = decisions;
    this.profiles = profiles;
    this.jwtDecoder = jwtDecoder;
    this.serviceClientId = serviceClientId;
    this.requiredScope = requiredScope;
  }

  @PostMapping(path = "/api/v1/identity/internal/authorization", produces = MediaType.APPLICATION_JSON_VALUE)
  ResponseEntity<String> decide(
      @AuthenticationPrincipal Jwt service,
      @RequestBody Inquiry inquiry,
      HttpServletRequest request) {
    requireServiceCaller(service);
    Jwt actor = actorToken(request.getHeader(ACTOR_HEADER));
    String body = decisions.execute(
        profiles.execute(identityOf(actor)),
        inquiry.organizationId(),
        inquiry.unitId(),
        inquiry.permission());
    return ResponseEntity.ok()
        .cacheControl(CacheControl.noStore())
        .header(CorrelationIdFilter.HEADER, correlation(request))
        .contentType(MediaType.APPLICATION_JSON)
        .body(body);
  }

  private void requireServiceCaller(Jwt service) {
    if (service == null) {
      throw new OrganizationAccessDeniedException();
    }
    String authorizedParty = service.getClaimAsString("azp");
    if (!serviceClientId.equals(authorizedParty)) {
      throw new OrganizationAccessDeniedException();
    }
    if (!hasScope(service.getClaimAsString("scope"), requiredScope)
        && !hasScopeList(service.getClaimAsStringList("scope"), requiredScope)
        && !hasScopeList(service.getClaimAsStringList("scp"), requiredScope)) {
      throw new OrganizationAccessDeniedException();
    }
  }

  private Jwt actorToken(String raw) {
    if (raw == null || raw.isBlank()) {
      throw new OrganizationAccessDeniedException();
    }
    try {
      Jwt actor = jwtDecoder.decode(raw.trim());
      if (serviceClientId.equals(actor.getClaimAsString("azp"))) {
        throw new OrganizationAccessDeniedException();
      }
      return actor;
    } catch (JwtException exception) {
      throw new OrganizationAccessDeniedException();
    }
  }

  private static ExternalIdentity identityOf(Jwt jwt) {
    if (jwt.getSubject() == null || jwt.getIssuer() == null) {
      throw new InvalidProfileException("O principal autenticado não tem issuer e subject.");
    }
    return new ExternalIdentity(jwt.getIssuer().toString(), jwt.getSubject());
  }

  private static boolean hasScope(String scope, String required) {
    if (scope == null || scope.isBlank()) {
      return false;
    }
    for (String part : scope.split(" ")) {
      if (required.equals(part)) {
        return true;
      }
    }
    return false;
  }

  private static boolean hasScopeList(java.util.List<String> scopes, String required) {
    return scopes != null && scopes.contains(required);
  }

  private static String correlation(HttpServletRequest request) {
    Object value = request.getAttribute(CorrelationIdFilter.HEADER);
    return value instanceof String text && !text.isBlank() ? text : "missing-correlation";
  }

  record Inquiry(UUID organizationId, UUID unitId, String permission) {
    Inquiry {
      if (organizationId == null) {
        throw new InvalidAuthorizationDecisionException("Informe a organização da operação.");
      }
      if (permission == null || permission.isBlank()) {
        throw new OrganizationAccessDeniedException();
      }
    }
  }
}
