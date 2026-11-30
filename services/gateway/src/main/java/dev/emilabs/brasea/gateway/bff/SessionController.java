package dev.emilabs.brasea.gateway.bff;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.security.Principal;
import org.springframework.http.CacheControl;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.core.oidc.user.OidcUser;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

@RestController
public class SessionController {

  @GetMapping("/api/v1/auth/session")
  public Mono<SessionView> session(ServerWebExchange exchange) {
    exchange.getResponse().getHeaders().setCacheControl(CacheControl.noStore().getHeaderValue());
    return exchange.getPrincipal()
        .filter(principal -> principal instanceof Authentication authentication
            && authentication.isAuthenticated()
            && !(authentication instanceof AnonymousAuthenticationToken))
        .map(SessionController::view)
        .defaultIfEmpty(new SessionView(false, null, null));
  }

  private static SessionView view(Principal principal) {
    if (principal instanceof Authentication authentication && authentication.getPrincipal() instanceof OidcUser oidc) {
      String name = oidc.getFullName();
      if (name == null || name.isBlank()) {
        name = oidc.getPreferredUsername();
      }
      return new SessionView(true, oidc.getSubject(), name);
    }
    if (principal instanceof Authentication authentication) {
      return new SessionView(true, authentication.getName(), authentication.getName());
    }
    return new SessionView(false, null, null);
  }

  @JsonInclude(JsonInclude.Include.NON_NULL)
  public record SessionView(boolean authenticated, String subject, String displayName) {}
}
