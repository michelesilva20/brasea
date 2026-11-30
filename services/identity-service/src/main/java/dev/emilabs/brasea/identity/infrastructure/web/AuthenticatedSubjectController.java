package dev.emilabs.brasea.identity.infrastructure.web;

import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthenticatedSubjectController {

  @GetMapping("/api/v1/identity/whoami")
  public AuthenticatedSubject whoami(@AuthenticationPrincipal Jwt jwt) {
    return new AuthenticatedSubject(jwt.getSubject(), jwt.getAudience() == null ? List.of() : jwt.getAudience());
  }

  public record AuthenticatedSubject(String subject, List<String> audience) {}
}
