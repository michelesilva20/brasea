package dev.emilabs.brasea.operations.foundation.adapter.web;

import dev.emilabs.brasea.operations.foundation.application.InspectAuthorizedContext;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class OperationalContextController {

  private final InspectAuthorizedContext context;

  OperationalContextController(InspectAuthorizedContext context) {
    this.context = context;
  }

  @GetMapping("/api/v1/operations/context")
  ResponseEntity<AuthorizedTenant> context(
      @AuthenticationPrincipal Jwt jwt,
      @RequestParam UUID organizationId,
      @RequestParam(required = false) UUID unitId,
      @RequestParam(required = false) String permission,
      HttpServletRequest request) {
    Object correlation = request.getAttribute(CorrelationIdFilter.HEADER);
    AuthorizedTenant tenant = context.execute(
        jwt.getTokenValue(),
        organizationId,
        unitId,
        permission,
        correlation instanceof String text ? text : null);
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(tenant);
  }
}
