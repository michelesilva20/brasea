package dev.emilabs.brasea.operations.ingredients.adapter.in.web;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Direction;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientView;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.Page;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.regex.Pattern;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

/** Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP de ingredientes. */
final class IngredientHttp {

  static final int DEFAULT_SIZE = 20;
  static final int MAX_SIZE = 100;
  static final int MAX_SEARCH = 100;
  private static final Pattern ETAG = Pattern.compile("(?:W/)?\"?(\\d{1,18})\"?");

  private IngredientHttp() {}

  static IngredientRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new IngredientRequest(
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
  static UUID resourceUuid(String value, Supplier<IngredientFailure> notFound) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw notFound.get();
    }
  }

  static Long version(String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      return null;
    }
    var matcher = ETAG.matcher(ifMatch.strip());
    if (!matcher.matches()) {
      throw IngredientFailure.versionConflict();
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
        throw IngredientFailure.invalidQuery("A página precisa ficar entre 0 e 100000.");
      }
      return page;
    } catch (NumberFormatException exception) {
      throw IngredientFailure.invalidQuery("A página precisa ser um número inteiro.");
    }
  }

  static int size(String value) {
    if (value == null || value.isBlank()) {
      return DEFAULT_SIZE;
    }
    try {
      int size = Integer.parseInt(value);
      if (size < 1 || size > MAX_SIZE) {
        throw IngredientFailure.invalidQuery("O tamanho da página precisa ficar entre 1 e " + MAX_SIZE + ".");
      }
      return size;
    } catch (NumberFormatException exception) {
      throw IngredientFailure.invalidQuery("O tamanho da página precisa ser um número inteiro.");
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
      throw IngredientFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  /** ACTIVE, ARCHIVED ou ALL (padrão: ACTIVE). Devolve nulo para todos. */
  static IngredientStatus status(String value) {
    if (value == null || value.isBlank() || "ACTIVE".equals(value)) {
      return IngredientStatus.ACTIVE;
    }
    if ("ARCHIVED".equals(value)) {
      return IngredientStatus.ARCHIVED;
    }
    if ("ALL".equals(value)) {
      return null;
    }
    throw IngredientFailure.invalidQuery("Status aceita ACTIVE, ARCHIVED ou ALL.");
  }

  static MeasurementDimension dimension(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (MeasurementDimension dimension : MeasurementDimension.values()) {
      if (dimension.name().equals(value)) {
        return dimension;
      }
    }
    throw IngredientFailure.invalidQuery("Dimensão aceita MASS, VOLUME ou COUNT.");
  }

  static MeasurementUnit unit(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (MeasurementUnit unit : MeasurementUnit.values()) {
      if (unit.name().equals(value)) {
        return unit;
      }
    }
    throw IngredientFailure.invalidQuery("Unidade aceita MG, G, KG, ML, L ou UNIT.");
  }

  static UUID optionalFilterUuid(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw IngredientFailure.invalidQuery("Filtro de categoria inválido.");
    }
  }

  static String[] sort(String value) {
    if (value == null || value.isBlank()) {
      return new String[] {"name", "asc"};
    }
    String[] parts = value.split(",", -1);
    if (parts.length > 2 || (parts.length == 2 && !parts[1].equals("asc") && !parts[1].equals("desc"))) {
      throw IngredientFailure.invalidQuery("Ordenação aceita campo,asc ou campo,desc.");
    }
    return new String[] {parts[0], parts.length == 2 ? parts[1] : "asc"};
  }

  static Direction direction(String[] sort) {
    return "desc".equals(sort[1]) ? Direction.DESC : Direction.ASC;
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void onlyFields(Map<String, Object> body, Set<String> allowed, Function<String, IngredientRuleViolation> error) {
    if (body == null || body.isEmpty()) {
      throw error.apply("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!allowed.contains(key)) {
        throw error.apply("Campo não permitido: " + key + ".");
      }
    }
  }

  static String text(Map<String, Object> body, String key, Function<String, IngredientRuleViolation> error) {
    Object value = body.get(key);
    if (value == null) {
      return null;
    }
    if (value instanceof String text) {
      return text;
    }
    throw error.apply("O campo " + key + " precisa ser texto.");
  }

  static UUID uuid(Map<String, Object> body, String key, Function<String, IngredientRuleViolation> error) {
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

  record IngredientBody(
      UUID id, UUID organizationId, UUID categoryId, String categoryName, String name, String description, String code,
      String measurementDimension, String baseUnit, String status, String createdAt, String updatedAt, long version) {

    static IngredientBody of(IngredientView view) {
      return new IngredientBody(view.id(), view.organizationId(), view.categoryId(), view.categoryName(), view.name(),
          view.description(), view.code(), view.dimension().name(), view.baseUnit().name(), view.status().name(),
          view.createdAt().toString(), view.updatedAt().toString(), view.version());
    }
  }

  record CategoryBody(
      UUID id, UUID organizationId, String name, String description, String status, long activeIngredientCount,
      String createdAt, String updatedAt, long version) {

    static CategoryBody of(CategoryView view) {
      return new CategoryBody(view.id(), view.organizationId(), view.name(), view.description(), view.status().name(),
          view.activeIngredientCount(), view.createdAt().toString(), view.updatedAt().toString(), view.version());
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
