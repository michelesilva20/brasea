package dev.emilabs.brasea.operations.menu;

import dev.emilabs.brasea.operations.foundation.adapter.identity.TestAuthorizationPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import dev.emilabs.brasea.operations.foundation.security.OperationsTestJwtConfiguration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

/**
 * Simula a decisão do Identity com a matriz técnica 2026.12.11 por pessoa, organização e
 * unidade. OWNER: tudo, em qualquer unidade da organização. MANAGER: catalog.read,
 * ingredients.read, inventory.* de leitura/contagem e recipes.read, costs.read, menu.read e menu.availability,
 * somente nas unidades atribuídas. KITCHEN: só recipes.read nas unidades atribuídas. CASHIER: nada de custo.
 * Vínculo suspenso: nada.
 */
final class MenuTestSupport {

  static final JsonMapper JSON = JsonMapper.builder().build();

  enum Role { OWNER, MANAGER, CASHIER, KITCHEN }

  record Member(UUID profileId, UUID organizationId, Role role, Set<UUID> units, boolean suspended) {}

  static final Map<String, Member> MEMBERS = new ConcurrentHashMap<>();
  /** Permissões efetivamente pedidas ao Identity. */
  static final List<String> REQUESTED = new CopyOnWriteArrayList<>();
  static volatile boolean identityDown;

  private static final Set<String> MANAGER_PERMISSIONS = Set.of(RequestedOperation.CATALOG_READ,
      RequestedOperation.INGREDIENTS_READ, RequestedOperation.INVENTORY_READ, RequestedOperation.INVENTORY_COUNT,
      RequestedOperation.RECIPES_READ, RequestedOperation.COSTS_READ, RequestedOperation.MENU_READ,
      RequestedOperation.MENU_AVAILABILITY);
  private static final Set<String> KITCHEN_PERMISSIONS = Set.of(RequestedOperation.RECIPES_READ);

  private MenuTestSupport() {}

  static String member(String subject, UUID organizationId, Role role, Set<UUID> units) {
    MEMBERS.put(subject, new Member(UUID.nameUUIDFromBytes(subject.getBytes()), organizationId, role, units, false));
    return OperationsTestJwtConfiguration.token(subject, List.of(OperationsTestJwtConfiguration.AUDIENCE), Instant.now().plusSeconds(900));
  }

  static void suspend(String subject) {
    Member member = MEMBERS.get(subject);
    MEMBERS.put(subject, new Member(member.profileId(), member.organizationId(), member.role(), member.units(), true));
  }

  static UUID profileOf(String subject) {
    return MEMBERS.get(subject).profileId();
  }

  static void bindDecider(Map<String, String> tokensBySubject, Map<UUID, Set<UUID>> organizationUnits) {
    TestAuthorizationPort.reset();
    identityDown = false;
    REQUESTED.clear();
    TestAuthorizationPort.decider = (token, request) -> decide(tokensBySubject, organizationUnits, token, request);
  }

  private static AuthorizedTenant decide(
      Map<String, String> tokens, Map<UUID, Set<UUID>> organizationUnits, String token, RequestedOperation request) {
    REQUESTED.add(request.permission());
    if (identityDown) {
      throw AuthorizationFailure.unavailable();
    }
    String subject = tokens.entrySet().stream().filter(entry -> entry.getValue().equals(token)).map(Map.Entry::getKey)
        .findFirst().orElseThrow(AuthorizationFailure::denied);
    Member member = MEMBERS.get(subject);
    if (member == null || member.suspended() || !member.organizationId().equals(request.organizationId())) {
      throw AuthorizationFailure.denied();
    }
    if (member.role() == Role.OWNER) {
      // O OWNER enxerga as unidades da própria organização, não as de outra.
      if (request.unitId() != null
          && !organizationUnits.getOrDefault(member.organizationId(), Set.of()).contains(request.unitId())) {
        throw AuthorizationFailure.unit();
      }
    } else if (request.unitId() == null || !member.units().contains(request.unitId())) {
      throw AuthorizationFailure.unit();
    }
    boolean allowed = switch (member.role()) {
      case OWNER -> true;
      case MANAGER -> MANAGER_PERMISSIONS.contains(request.permission());
      case KITCHEN -> KITCHEN_PERMISSIONS.contains(request.permission());
      case CASHIER -> false;
    };
    if (!allowed) {
      throw AuthorizationFailure.denied();
    }
    return new AuthorizedTenant(member.profileId(), member.organizationId(), request.unitId(), request.permission(), null);
  }

  record Response(int status, HttpHeaders headers, String body) {

    @SuppressWarnings("unchecked")
    Map<String, Object> json() {
      return JSON.readValue(body, Map.class);
    }

    String field(String name) {
      Object value = json().get(name);
      return value == null ? null : value.toString();
    }

    String code() {
      return field("code");
    }

    @SuppressWarnings("unchecked")
    List<Map<String, Object>> items() {
      return (List<Map<String, Object>>) json().get("items");
    }
  }

  static Response call(RestClient client, HttpMethod method, String path, String token, Object body, Map<String, String> headers) {
    var spec = client.method(method).uri(path).headers(h -> {
      if (token != null) {
        h.setBearerAuth(token);
      }
      headers.forEach(h::set);
    });
    if (body != null) {
      spec = spec.contentType(MediaType.APPLICATION_JSON).body(body instanceof String text ? text : JSON.writeValueAsString(body));
    }
    return spec.exchange((request, response) -> new Response(
        response.getStatusCode().value(), response.getHeaders(), new String(response.getBody().readAllBytes())));
  }
}
