package dev.emilabs.brasea.operations.menu.adapter.in.web;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import dev.emilabs.brasea.operations.menu.application.MenuFailure;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Candidate;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Placement;
import dev.emilabs.brasea.operations.menu.application.MenuModels.SectionView;
import dev.emilabs.brasea.operations.menu.domain.Availability;
import dev.emilabs.brasea.operations.menu.domain.MenuOrder;
import dev.emilabs.brasea.operations.menu.domain.MenuPrice;
import dev.emilabs.brasea.operations.menu.domain.MenuRuleViolation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP do cardápio. Preços
 * entram e saem como texto decimal: número JSON é recusado para que nenhum valor passe por
 * ponto flutuante binário.
 */
final class MenuHttp {

  static final int MAX_SEARCH = 100;
  private static final Pattern ETAG = Pattern.compile("(?:W/)?\"?(\\d{1,18})\"?");

  private MenuHttp() {}

  static MenuRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new MenuRequest(
        jwt.getTokenValue(),
        tenantUuid(organizationId),
        unitId == null || unitId.isBlank() ? null : tenantUuid(unitId),
        correlation instanceof String text ? text : null);
  }

  static UUID tenantUuid(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw AuthorizationFailure.contextInvalid();
    }
  }

  /** Identificador de item malformado responde como não encontrado, sem distinguir. */
  static UUID itemId(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw MenuFailure.itemNotFound();
    }
  }

  static UUID filterUuid(String value, String name, boolean required) {
    if (value == null || value.isBlank()) {
      if (required) {
        throw MenuFailure.invalidQuery("Informe " + name + ".");
      }
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw MenuFailure.invalidQuery("Filtro " + name + " inválido.");
    }
  }

  static String search(String value) {
    if (value == null) {
      return null;
    }
    String trimmed = value.strip();
    if (trimmed.isEmpty()) {
      return null;
    }
    if (trimmed.length() > MAX_SEARCH || trimmed.codePoints().anyMatch(Character::isISOControl)) {
      throw MenuFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  /** ALL (padrão) = nulo. */
  static Availability availability(String value) {
    if (value == null || value.isBlank() || "ALL".equals(value)) {
      return null;
    }
    for (Availability availability : Availability.values()) {
      if (availability.name().equals(value)) {
        return availability;
      }
    }
    throw MenuFailure.invalidQuery("Disponibilidade aceita AVAILABLE, PAUSED ou ALL.");
  }

  static Long version(String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      return null;
    }
    var matcher = ETAG.matcher(ifMatch.strip());
    if (!matcher.matches()) {
      throw MenuFailure.versionConflict();
    }
    return Long.parseLong(matcher.group(1));
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void onlyFields(Map<String, Object> body, Set<String> allowed) {
    if (body == null) {
      throw MenuRuleViolation.validation("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!allowed.contains(key)) {
        throw MenuRuleViolation.validation("Campo não permitido: " + key + ".");
      }
    }
  }

  static List<UUID> productIds(Map<String, Object> body) {
    onlyFields(body, Set.of("productIds"));
    if (!(body.get("productIds") instanceof List<?> list)) {
      throw MenuRuleViolation.validation("Informe productIds como lista.");
    }
    List<UUID> ids = new ArrayList<>();
    for (Object value : list) {
      ids.add(uuid(value, "productIds"));
    }
    return ids;
  }

  /** Corpo de PATCH: unitPrice obrigatório; nulo volta ao preço do catálogo. */
  static String[] unitPrice(Map<String, Object> body) {
    onlyFields(body, Set.of("unitPrice"));
    if (!body.containsKey("unitPrice")) {
      throw MenuRuleViolation.validation("Informe unitPrice (nulo volta ao preço do catálogo).");
    }
    Object value = body.get("unitPrice");
    if (value == null) {
      return null;
    }
    if (!(value instanceof Map<?, ?> price)) {
      throw MenuRuleViolation.invalidPrice("unitPrice precisa ter amount e currency.");
    }
    for (Object key : price.keySet()) {
      if (!"amount".equals(key) && !"currency".equals(key)) {
        throw MenuRuleViolation.validation("Campo não permitido em unitPrice: " + key + ".");
      }
    }
    Object amount = price.get("amount");
    Object currency = price.get("currency");
    if (!(amount instanceof String) || !(currency instanceof String)) {
      throw MenuRuleViolation.invalidPrice("O preço precisa ser texto decimal, por exemplo \"12.50\", com a moeda.");
    }
    return new String[] {(String) amount, (String) currency};
  }

  static String reason(Map<String, Object> body) {
    if (body == null) {
      return null;
    }
    onlyFields(body, Set.of("reason"));
    Object value = body.get("reason");
    if (value == null) {
      return null;
    }
    if (!(value instanceof String text)) {
      throw MenuRuleViolation.validation("O motivo precisa ser texto.");
    }
    return text;
  }

  static MenuOrder order(Map<String, Object> body) {
    onlyFields(body, Set.of("sections"));
    if (!(body.get("sections") instanceof List<?> list)) {
      throw MenuRuleViolation.invalidOrder("Informe sections como lista.");
    }
    if (list.size() > MenuOrder.MAX_SECTIONS) {
      throw MenuRuleViolation.invalidOrder("O cardápio aceita até " + MenuOrder.MAX_SECTIONS + " seções.");
    }
    List<MenuOrder.Section> sections = new ArrayList<>();
    for (Object entry : list) {
      if (!(entry instanceof Map<?, ?> section)) {
        throw MenuRuleViolation.invalidOrder("Cada seção precisa de categoryId e itemIds.");
      }
      for (Object key : section.keySet()) {
        if (!"categoryId".equals(key) && !"itemIds".equals(key)) {
          throw MenuRuleViolation.validation("Campo não permitido na seção: " + key + ".");
        }
      }
      if (!(section.get("itemIds") instanceof List<?> items)) {
        throw MenuRuleViolation.invalidOrder("Cada seção precisa de itemIds como lista.");
      }
      if (items.size() > MenuOrder.MAX_ITEMS) {
        throw MenuRuleViolation.invalidOrder("Uma seção aceita até " + MenuOrder.MAX_ITEMS + " itens.");
      }
      List<UUID> ids = new ArrayList<>();
      for (Object item : items) {
        ids.add(uuid(item, "itemIds"));
      }
      sections.add(new MenuOrder.Section(uuid(section.get("categoryId"), "categoryId"), ids));
    }
    return new MenuOrder(sections);
  }

  private static UUID uuid(Object value, String name) {
    if (!(value instanceof String text)) {
      throw MenuRuleViolation.validation("O campo " + name + " precisa ter identificadores válidos.");
    }
    try {
      return UUID.fromString(text);
    } catch (RuntimeException exception) {
      throw MenuRuleViolation.validation("O campo " + name + " precisa ter identificadores válidos.");
    }
  }

  record MoneyBody(String amount, String currency) {
    static MoneyBody of(Money money) {
      return money == null ? null : new MoneyBody(money.plain(), money.currency());
    }
  }

  record MenuItemBody(
      UUID id, UUID unitId, UUID productId, String productName, String productSku, UUID categoryId, int position,
      MoneyBody effectivePrice, String priceSource, MoneyBody catalogPrice, MoneyBody unitPrice, String availability,
      String pauseReason, boolean hasRecipe, long version, String updatedAt) {

    static MenuItemBody of(MenuItemView view) {
      MenuPrice price = view.price();
      return new MenuItemBody(view.id(), view.unitId(), view.productId(), view.productName(), view.productSku(),
          view.categoryId(), view.position(), MoneyBody.of(price.effective()), price.source().name(),
          MoneyBody.of(view.catalogPrice()), MoneyBody.of(view.unitPrice()), view.availability().name(),
          view.pauseReason(), view.hasRecipe(), view.version(), view.updatedAt().toString());
    }
  }

  record SectionBody(UUID categoryId, String name, int position, List<MenuItemBody> items) {
    static SectionBody of(SectionView view) {
      return new SectionBody(view.categoryId(), view.name(), view.position(),
          view.items().stream().map(MenuItemBody::of).toList());
    }
  }

  record MenuBody(UUID unitId, long version, List<SectionBody> sections) {
    static MenuBody of(MenuView view) {
      return new MenuBody(view.unitId(), view.version(), view.sections().stream().map(SectionBody::of).toList());
    }
  }

  record ItemListBody(List<MenuItemBody> items) {}

  record CandidateBody(
      UUID productId, String name, String sku, UUID categoryId, String categoryName, MoneyBody catalogPrice,
      boolean hasRecipe) {
    static CandidateBody of(Candidate candidate) {
      return new CandidateBody(candidate.productId(), candidate.name(), candidate.sku(), candidate.categoryId(),
          candidate.categoryName(), MoneyBody.of(candidate.catalogPrice()), candidate.hasRecipe());
    }
  }

  record CandidateListBody(List<CandidateBody> items) {}

  record PlacementBody(UUID unitId, UUID itemId, MoneyBody effectivePrice, String priceSource, String availability) {
    static PlacementBody of(Placement placement) {
      MenuPrice price = placement.price();
      return new PlacementBody(placement.unitId(), placement.itemId(), MoneyBody.of(price.effective()),
          price.source().name(), placement.availability().name());
    }
  }

  record PlacementListBody(UUID productId, List<PlacementBody> items) {}

  static <T> ResponseEntity<T> ok(T body, Long version, boolean replayed) {
    var builder = ResponseEntity.ok().cacheControl(CacheControl.noStore());
    if (version != null) {
      builder.eTag("\"" + version + "\"");
    }
    if (replayed) {
      builder.header("Idempotent-Replayed", "true");
    }
    return builder.body(body);
  }

  static <T> ResponseEntity<T> created(T body, boolean replayed) {
    var builder = ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore());
    if (replayed) {
      builder.header("Idempotent-Replayed", "true");
    }
    return builder.body(body);
  }

  static ResponseEntity<Void> noContent(boolean replayed) {
    var builder = ResponseEntity.noContent().cacheControl(CacheControl.noStore());
    if (replayed) {
      builder.header("Idempotent-Replayed", "true");
    }
    return builder.build();
  }
}
