package dev.emilabs.brasea.identity.profile.adapter.web;

import java.util.Map;
import dev.emilabs.brasea.identity.infrastructure.security.ProblemJson;
import dev.emilabs.brasea.identity.infrastructure.web.CorrelationIdFilter;
import dev.emilabs.brasea.identity.profile.application.AuthenticatedPerson;
import dev.emilabs.brasea.identity.profile.application.EnsureUserProfile;
import dev.emilabs.brasea.identity.profile.application.GetCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.application.UpdateCurrentUserProfile;
import dev.emilabs.brasea.identity.profile.domain.DisplayName;
import dev.emilabs.brasea.identity.profile.domain.EmailAddress;
import dev.emilabs.brasea.identity.profile.domain.ExternalIdentity;
import dev.emilabs.brasea.identity.profile.domain.InvalidProfileException;
import dev.emilabs.brasea.identity.profile.domain.ProfileNotFoundException;
import dev.emilabs.brasea.identity.profile.domain.ProfileSuspendedException;
import dev.emilabs.brasea.identity.profile.domain.ProfileVersionConflictException;
import dev.emilabs.brasea.identity.profile.domain.ProvisioningDisabledException;
import dev.emilabs.brasea.identity.profile.domain.UserProfile;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestController
class CurrentProfileController {

  private final EnsureUserProfile ensure;
  private final GetCurrentUserProfile current;
  private final UpdateCurrentUserProfile update;

  CurrentProfileController(EnsureUserProfile ensure, GetCurrentUserProfile current, UpdateCurrentUserProfile update) {
    this.ensure = ensure;
    this.current = current;
    this.update = update;
  }

  @GetMapping("/api/v1/identity/profiles/me")
  ResponseEntity<ProfileResponse> read(@AuthenticationPrincipal Jwt jwt, HttpServletResponse response) {
    UserProfile profile = current.execute(identityOf(jwt));
    return ResponseEntity.ok().eTag(etag(profile.version())).cacheControl(noStore()).body(ProfileResponse.from(profile));
  }

  @PutMapping("/api/v1/identity/profiles/me")
  ResponseEntity<ProfileResponse> ensureProfile(
      @AuthenticationPrincipal Jwt jwt, HttpServletRequest request, HttpServletResponse response) {
    var result = ensure.execute(personOf(jwt), correlation(request));
    UserProfile profile = result.profile();
    return ResponseEntity.status(result.created() ? HttpStatus.CREATED : HttpStatus.OK)
        .eTag(etag(profile.version()))
        .cacheControl(noStore())
        .body(ProfileResponse.from(profile));
  }

  @PatchMapping("/api/v1/identity/profiles/me")
  ResponseEntity<ProfileResponse> rename(
      @AuthenticationPrincipal Jwt jwt,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody Map<String, Object> body,
      HttpServletRequest request) {
    if (ifMatch == null || ifMatch.isBlank()) {
      throw new MissingProfileVersionException();
    }
    if (body.size() != 1 || !(body.get("displayName") instanceof String displayName)) {
      throw new InvalidProfileException("A atualização aceita somente o nome de apresentação.");
    }
    UserProfile profile = update.execute(
        identityOf(jwt), new DisplayName(displayName), versionOf(ifMatch), correlation(request));
    return ResponseEntity.ok().eTag(etag(profile.version())).cacheControl(noStore()).body(ProfileResponse.from(profile));
  }

  private static ExternalIdentity identityOf(Jwt jwt) {
    if (jwt.getSubject() == null || jwt.getIssuer() == null) {
      throw new InvalidProfileException("O principal autenticado não tem issuer e subject.");
    }
    return new ExternalIdentity(jwt.getIssuer().toString(), jwt.getSubject());
  }

  private static AuthenticatedPerson personOf(Jwt jwt) {
    return new AuthenticatedPerson(identityOf(jwt), suggestedName(jwt), emailOf(jwt));
  }

  private static DisplayName suggestedName(Jwt jwt) {
    String name = jwt.getClaimAsString("name");
    if (usable(name)) {
      return new DisplayName(name);
    }
    String given = jwt.getClaimAsString("given_name");
    String family = jwt.getClaimAsString("family_name");
    String combined = ((given == null ? "" : given) + " " + (family == null ? "" : family)).trim();
    if (usable(combined)) {
      return new DisplayName(combined);
    }
    String preferred = jwt.getClaimAsString("preferred_username");
    if (usable(preferred)) {
      return new DisplayName(preferred);
    }
    return new DisplayName("Usuário");
  }

  private static boolean usable(String value) {
    if (value == null) {
      return false;
    }
    String trimmed = value.trim();
    return trimmed.length() >= 2 && trimmed.length() <= 80;
  }

  private static EmailAddress emailOf(Jwt jwt) {
    Object verified = jwt.getClaim("email_verified");
    return new EmailAddress(jwt.getClaimAsString("email"), Boolean.TRUE.equals(verified));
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
      throw new ProfileVersionConflictException();
    }
  }

  private static String etag(long version) {
    return "\"" + version + "\"";
  }

  private static org.springframework.http.CacheControl noStore() {
    return org.springframework.http.CacheControl.noStore();
  }

  record ProfileResponse(
      UUID id,
      String displayName,
      String email,
      boolean emailVerified,
      String status,
      Instant createdAt,
      Instant updatedAt,
      long version) {

    static ProfileResponse from(UserProfile profile) {
      return new ProfileResponse(
          profile.id(),
          profile.displayName().value(),
          profile.email().value(),
          profile.email().verified(),
          profile.status().name(),
          profile.createdAt(),
          profile.updatedAt(),
          profile.version());
    }
  }
}

class MissingProfileVersionException extends RuntimeException {}

@RestControllerAdvice
class ProfileExceptionHandler {

  @ExceptionHandler(ProfileNotFoundException.class)
  void missing(ProfileNotFoundException exception, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    problem(request, response, 404, "Perfil não encontrado.", exception.getMessage(), "PROFILE_NOT_FOUND");
  }

  @ExceptionHandler(ProvisioningDisabledException.class)
  void disabled(ProvisioningDisabledException exception, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    problem(request, response, 403, "Provisionamento indisponível.", exception.getMessage(), "PROFILE_PROVISIONING_DISABLED");
  }

  @ExceptionHandler(ProfileSuspendedException.class)
  void suspended(ProfileSuspendedException exception, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    problem(request, response, 403, "Perfil suspenso.", exception.getMessage(), "PROFILE_SUSPENDED");
  }

  @ExceptionHandler(InvalidProfileException.class)
  void invalid(InvalidProfileException exception, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    problem(request, response, 400, "Perfil inválido.", exception.getMessage(), "PROFILE_VALIDATION_FAILED");
  }

  @ExceptionHandler(org.springframework.http.converter.HttpMessageNotReadableException.class)
  void unreadable(HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    problem(request, response, 400, "Perfil inválido.", "O corpo da atualização não é aceito.", "PROFILE_VALIDATION_FAILED");
  }

  @ExceptionHandler({ProfileVersionConflictException.class, MissingProfileVersionException.class})
  void conflict(RuntimeException exception, HttpServletRequest request, HttpServletResponse response) throws java.io.IOException {
    int status = exception instanceof MissingProfileVersionException ? 428 : 412;
    problem(request, response, status, "Conflito de versão.", "A versão enviada não corresponde ao perfil atual.", "PROFILE_VERSION_CONFLICT");
  }

  private static void problem(
      HttpServletRequest request, HttpServletResponse response, int status, String title, String detail, String code)
      throws java.io.IOException {
    Object correlation = request.getAttribute(CorrelationIdFilter.HEADER);
    String id = correlation instanceof String text ? text : java.util.UUID.randomUUID().toString();
    response.setStatus(status);
    response.setCharacterEncoding("UTF-8");
    response.setContentType("application/problem+json");
    response.setHeader("Cache-Control", "no-store");
    response.setHeader(CorrelationIdFilter.HEADER, id);
    response.getWriter().write(ProblemJson.of(title, status, detail, request.getRequestURI(), id, code));
  }
}
