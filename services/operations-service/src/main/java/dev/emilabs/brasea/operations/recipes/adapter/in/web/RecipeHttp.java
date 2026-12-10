package dev.emilabs.brasea.operations.recipes.adapter.in.web;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import dev.emilabs.brasea.operations.recipes.application.RecipeFailure;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ContentView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Direction;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.ItemView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.Page;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeRequest;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.RecipeView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionListView;
import dev.emilabs.brasea.operations.recipes.application.RecipeModels.VersionView;
import dev.emilabs.brasea.operations.recipes.domain.RecipeContent.ItemInput;
import dev.emilabs.brasea.operations.recipes.domain.RecipeQuantities;
import dev.emilabs.brasea.operations.recipes.domain.RecipeRuleViolation;
import dev.emilabs.brasea.operations.recipes.domain.RecipeStatus;
import dev.emilabs.brasea.operations.recipes.domain.RecipeYield;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.ArrayList;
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

/** Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP de fichas técnicas. */
final class RecipeHttp {

  static final int DEFAULT_SIZE = 20;
  static final int MAX_SIZE = 100;
  static final int MAX_SEARCH = 100;
  private static final Pattern ETAG = Pattern.compile("(?:W/)?\"?(\\d{1,18})\"?");

  private RecipeHttp() {}

  static RecipeRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new RecipeRequest(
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
  static UUID recipeId(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw RecipeFailure.recipeNotFound();
    }
  }

  static int versionNumber(String value) {
    try {
      int number = Integer.parseInt(value);
      if (number < 1) {
        throw RecipeFailure.versionNotFound();
      }
      return number;
    } catch (NumberFormatException exception) {
      throw RecipeFailure.versionNotFound();
    }
  }

  static Long version(String ifMatch) {
    if (ifMatch == null || ifMatch.isBlank()) {
      return null;
    }
    var matcher = ETAG.matcher(ifMatch.strip());
    if (!matcher.matches()) {
      throw RecipeFailure.versionConflict();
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
        throw RecipeFailure.invalidQuery("A página precisa ficar entre 0 e 100000.");
      }
      return page;
    } catch (NumberFormatException exception) {
      throw RecipeFailure.invalidQuery("A página precisa ser um número inteiro.");
    }
  }

  static int size(String value) {
    if (value == null || value.isBlank()) {
      return DEFAULT_SIZE;
    }
    try {
      int size = Integer.parseInt(value);
      if (size < 1 || size > MAX_SIZE) {
        throw RecipeFailure.invalidQuery("O tamanho da página precisa ficar entre 1 e " + MAX_SIZE + ".");
      }
      return size;
    } catch (NumberFormatException exception) {
      throw RecipeFailure.invalidQuery("O tamanho da página precisa ser um número inteiro.");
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
      throw RecipeFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  /** ACTIVE, ARCHIVED ou ALL (padrão: ACTIVE). Devolve nulo para todos. */
  static RecipeStatus status(String value) {
    if (value == null || value.isBlank() || "ACTIVE".equals(value)) {
      return RecipeStatus.ACTIVE;
    }
    if ("ARCHIVED".equals(value)) {
      return RecipeStatus.ARCHIVED;
    }
    if ("ALL".equals(value)) {
      return null;
    }
    throw RecipeFailure.invalidQuery("Status aceita ACTIVE, ARCHIVED ou ALL.");
  }

  static UUID filterUuid(String value, String name) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw RecipeFailure.invalidQuery("Filtro " + name + " inválido.");
    }
  }

  static String[] sort(String value) {
    if (value == null || value.isBlank()) {
      return new String[] {"name", "asc"};
    }
    String[] parts = value.split(",", -1);
    if (parts.length > 2 || (parts.length == 2 && !parts[1].equals("asc") && !parts[1].equals("desc"))) {
      throw RecipeFailure.invalidQuery("Ordenação aceita campo,asc ou campo,desc.");
    }
    return new String[] {parts[0], parts.length == 2 ? parts[1] : "asc"};
  }

  static Direction direction(String[] sort) {
    return "desc".equals(sort[1]) ? Direction.DESC : Direction.ASC;
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void onlyFields(Map<String, Object> body, Set<String> allowed) {
    if (body == null || body.isEmpty()) {
      throw RecipeRuleViolation.validation("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!allowed.contains(key)) {
        throw RecipeRuleViolation.validation("Campo não permitido: " + key + ".");
      }
    }
  }

  static String text(Map<String, Object> body, String key) {
    Object value = body.get(key);
    if (value == null) {
      return null;
    }
    if (value instanceof String text) {
      return text;
    }
    if ("quantity".equals(key)) {
      throw RecipeRuleViolation.quantity("A quantidade precisa ser enviada como texto decimal, por exemplo \"1.250\".");
    }
    throw RecipeRuleViolation.validation("O campo " + key + " precisa ser texto.");
  }

  static UUID uuid(Map<String, Object> body, String key) {
    String text = text(body, key);
    if (text == null) {
      return null;
    }
    try {
      return UUID.fromString(text);
    } catch (RuntimeException exception) {
      throw RecipeRuleViolation.validation("O campo " + key + " precisa ser um identificador válido.");
    }
  }

  @SuppressWarnings("unchecked")
  static Map<String, Object> object(Object value, String field, Set<String> allowed) {
    if (!(value instanceof Map<?, ?> map)) {
      throw RecipeRuleViolation.validation("O campo " + field + " precisa ser um objeto.");
    }
    for (Object key : map.keySet()) {
      if (!allowed.contains(key)) {
        throw RecipeRuleViolation.validation("Campo não permitido em " + field + ": " + key + ".");
      }
    }
    return (Map<String, Object>) map;
  }

  static List<?> array(Map<String, Object> body, String key) {
    Object value = body.get(key);
    if (value == null) {
      throw RecipeRuleViolation.validation("Informe o campo " + key + " (lista, possivelmente vazia).");
    }
    if (value instanceof List<?> list) {
      return list;
    }
    throw RecipeRuleViolation.validation("O campo " + key + " precisa ser uma lista.");
  }

  static List<ItemInput> items(Map<String, Object> body) {
    List<ItemInput> items = new ArrayList<>();
    for (Object raw : array(body, "items")) {
      Map<String, Object> item = object(raw, "items", Set.of("ingredientId", "quantity", "unit"));
      items.add(new ItemInput(uuid(item, "ingredientId"), text(item, "quantity"), text(item, "unit")));
    }
    return items;
  }

  static List<String> steps(Map<String, Object> body) {
    List<String> steps = new ArrayList<>();
    for (Object raw : array(body, "steps")) {
      if (!(raw instanceof String text)) {
        throw RecipeRuleViolation.validation("Cada passo do modo de preparo precisa ser texto.");
      }
      steps.add(text);
    }
    return steps;
  }

  static String decimal(BigDecimal value) {
    return value == null ? null : RecipeQuantities.normalize(value).toPlainString();
  }

  record YieldBody(String quantity, String unit) {
    static YieldBody of(RecipeYield yield) {
      return yield == null ? null : new YieldBody(decimal(yield.quantity()), yield.unit().name());
    }
  }

  record ItemBody(
      UUID ingredientId, String ingredientName, String ingredientStatus, String measurementDimension, String quantity,
      String unit, String canonicalQuantity, String canonicalUnit) {

    static ItemBody of(ItemView view) {
      return new ItemBody(view.ingredientId(), view.ingredientName(), view.ingredientArchived() ? "ARCHIVED" : "ACTIVE",
          view.dimension().name(), decimal(view.quantity()), view.unit().name(), decimal(view.canonicalQuantity()),
          view.dimension().canonicalUnit().name());
    }
  }

  record ContentBody(YieldBody yield, List<ItemBody> items, List<String> steps, String notes) {
    static ContentBody of(ContentView view) {
      return new ContentBody(YieldBody.of(view.yield()), view.items().stream().map(ItemBody::of).toList(), view.steps(),
          view.notes());
    }
  }

  record RecipeBody(
      UUID id, UUID organizationId, String name, String description, UUID productId, String productName,
      String productStatus, String status, Integer currentVersion, String publishedAt, boolean hasUnpublishedChanges,
      ContentBody draft, String createdAt, String updatedAt, long version) {

    static RecipeBody of(RecipeView view) {
      return new RecipeBody(view.id(), view.organizationId(), view.name(), view.description(), view.productId(),
          view.productName(), view.productStatus(), view.status().name(), view.currentVersion(),
          view.publishedAt() == null ? null : view.publishedAt().toString(), view.unpublishedChanges(),
          ContentBody.of(view.draft()), view.createdAt().toString(), view.updatedAt().toString(), view.version());
    }
  }

  record RecipeListBody(
      UUID id, UUID organizationId, String name, String description, UUID productId, String productName,
      String productStatus, String status, Integer currentVersion, String publishedAt, boolean hasUnpublishedChanges,
      int draftItemCount, String createdAt, String updatedAt, long version) {

    static RecipeListBody of(RecipeListView view) {
      return new RecipeListBody(view.id(), view.organizationId(), view.name(), view.description(), view.productId(),
          view.productName(), view.productStatus(), view.status().name(), view.currentVersion(),
          view.publishedAt() == null ? null : view.publishedAt().toString(), view.unpublishedChanges(),
          view.draftItemCount(), view.createdAt().toString(), view.updatedAt().toString(), view.version());
    }
  }

  record VersionBody(
      UUID recipeId, int number, boolean current, String publishedAt, UUID publishedByProfileId, ContentBody content) {

    static VersionBody of(VersionView view) {
      return new VersionBody(view.recipeId(), view.number(), view.current(), view.publishedAt().toString(),
          view.publishedBy(), ContentBody.of(view.content()));
    }
  }

  record VersionListBody(
      int number, boolean current, String publishedAt, UUID publishedByProfileId, int itemCount, YieldBody yield) {

    static VersionListBody of(VersionListView view) {
      return new VersionListBody(view.number(), view.current(), view.publishedAt().toString(), view.publishedBy(),
          view.itemCount(), YieldBody.of(view.yield()));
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
