package dev.emilabs.brasea.operations.catalog.adapter.in.web;

import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

/** Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP do catálogo. */
final class CatalogHttp {

  static final int DEFAULT_SIZE = 20;
  static final int MAX_SIZE = 100;
  static final int MAX_SEARCH = 100;
  private static final Pattern ETAG = Pattern.compile("(?:W/)?\"?(\\d{1,18})\"?");

  private CatalogHttp() {}

  static CatalogRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new CatalogRequest(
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

  /** Identificador de recurso malformado responde como não encontrado, sem distinguir. */
  static UUID resourceUuid(String value, Function<Void, CatalogFailure> notFound) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw notFound.apply(null);
    }
  }

  static Long version(String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      return null;
    }
    var matcher = ETAG.matcher(ifMatch.strip());
    if (!matcher.matches()) {
      throw CatalogFailure.versionConflict();
    }
    return Long.parseLong(matcher.group(1));
  }

  static int page(String value) {
    if (value == null || value.isBlank()) {
      return 0;
    }
    try {
      int page = Integer.parseInt(value);
      if (page < 0 || page > 100_000) {
        throw CatalogFailure.invalidQuery("A página precisa ficar entre 0 e 100000.");
      }
      return page;
    } catch (NumberFormatException exception) {
      throw CatalogFailure.invalidQuery("A página precisa ser um número inteiro.");
    }
  }

  static int size(String value) {
    if (value == null || value.isBlank()) {
      return DEFAULT_SIZE;
    }
    try {
      int size = Integer.parseInt(value);
      if (size < 1 || size > MAX_SIZE) {
        throw CatalogFailure.invalidQuery("O tamanho da página precisa ficar entre 1 e " + MAX_SIZE + ".");
      }
      return size;
    } catch (NumberFormatException exception) {
      throw CatalogFailure.invalidQuery("O tamanho da página precisa ser um número inteiro.");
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
      throw CatalogFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  /** ACTIVE, ARCHIVED ou ALL (padrão: ACTIVE). Devolve nulo para todos. */
  static CatalogStatus status(String value) {
    if (value == null || value.isBlank() || "ACTIVE".equals(value)) {
      return CatalogStatus.ACTIVE;
    }
    if ("ARCHIVED".equals(value)) {
      return CatalogStatus.ARCHIVED;
    }
    if ("ALL".equals(value)) {
      return null;
    }
    throw CatalogFailure.invalidQuery("Status aceita ACTIVE, ARCHIVED ou ALL.");
  }

  static UUID optionalFilterUuid(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw CatalogFailure.invalidQuery("Filtro de categoria inválido.");
    }
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void onlyFields(Map<String, Object> body, Set<String> allowed, Function<String, CatalogRuleViolation> error) {
    if (body == null || body.isEmpty()) {
      throw error.apply("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!allowed.contains(key)) {
        throw error.apply("Campo não permitido: " + key + ".");
      }
    }
  }

  static String text(Map<String, Object> body, String key, Function<String, CatalogRuleViolation> error) {
    Object value = body.get(key);
    if (value == null) {
      return null;
    }
    if (value instanceof String text) {
      return text;
    }
    throw error.apply("O campo " + key + " precisa ser texto.");
  }

  static UUID uuid(Map<String, Object> body, String key, Function<String, CatalogRuleViolation> error) {
    String text = text(body, key, error);
    if (text == null) {
      return null;
    }
    try {
      return UUID.fromString(text);
    } catch (RuntimeException exception) {
      throw error.apply("O campo " + key + " precisa ser um identificador válido.");
    }
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> object(Map<String, Object> body, String key, Function<String, CatalogRuleViolation> error) {
    Object value = body.get(key);
    if (value == null) {
      return null;
    }
    if (value instanceof Map<?, ?> map) {
      return (Map<String, Object>) map;
    }
    throw error.apply("O campo " + key + " precisa ser um objeto.");
  }

  record Price(String amount, String currency) {}

  record ProductBody(
      UUID id, UUID organizationId, UUID categoryId, String categoryName, String name, String description, String sku,
      Price basePrice, String status, String createdAt, String updatedAt, long version) {

    static ProductBody of(ProductView view) {
      return new ProductBody(view.id(), view.organizationId(), view.categoryId(), view.categoryName(), view.name(),
          view.description(), view.sku(), new Price(view.basePriceAmount(), view.basePriceCurrency()), view.status().name(),
          view.createdAt().toString(), view.updatedAt().toString(), view.version());
    }
  }

  record CategoryBody(
      UUID id, UUID organizationId, String name, String description, String status, long activeProductCount,
      String createdAt, String updatedAt, long version) {

    static CategoryBody of(CategoryView view) {
      return new CategoryBody(view.id(), view.organizationId(), view.name(), view.description(), view.status().name(),
          view.activeProductCount(), view.createdAt().toString(), view.updatedAt().toString(), view.version());
    }
  }

  record PageBody<T>(List<T> items, int page, int size, long totalElements, long totalPages) {

    static <S, T> PageBody<T> of(Page<S> page, Function<S, T> mapper) {
      return new PageBody<>(page.items().stream().map(mapper).toList(), page.page(), page.size(), page.totalElements(),
          page.totalPages());
    }
  }

  static <T> ResponseEntity<T> ok(T body, Long version) {
    var builder = ResponseEntity.ok().cacheControl(CacheControl.noStore());
    if (version != null) {
      builder.eTag("\"" + version + "\"");
    }
    return builder.body(body);
  }

  static <T> ResponseEntity<T> created(T body, long version, boolean replayed) {
    var builder = ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore()).eTag("\"" + version + "\"");
    if (replayed) {
      builder.header("Idempotent-Replayed", "true");
    }
    return builder.body(body);
  }
}
