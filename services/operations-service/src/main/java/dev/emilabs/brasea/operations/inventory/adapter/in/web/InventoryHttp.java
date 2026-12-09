package dev.emilabs.brasea.operations.inventory.adapter.in.web;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventoryRequest;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementView;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Page;
import dev.emilabs.brasea.operations.inventory.domain.InventoryRuleViolation;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import dev.emilabs.brasea.operations.inventory.domain.StockLedger;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP de estoque.
 * Quantidades entram e saem como texto decimal: número JSON é recusado para que nenhum valor
 * passe por ponto flutuante binário.
 */
final class InventoryHttp {

  static final int DEFAULT_SIZE = 20;
  static final int MAX_SIZE = 100;
  static final int MAX_SEARCH = 100;

  private InventoryHttp() {}

  static InventoryRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new InventoryRequest(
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
  static UUID resourceUuid(String value, java.util.function.Supplier<InventoryFailure> notFound) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw notFound.get();
    }
  }

  static int page(String value) {
    if (value == null || value.isBlank()) {
      return 0;
    }
    try {
      int page = Integer.parseInt(value);
      if (page < 0 || page > 100_000) {
        throw InventoryFailure.invalidQuery("A página precisa ficar entre 0 e 100000.");
      }
      return page;
    } catch (NumberFormatException exception) {
      throw InventoryFailure.invalidQuery("A página precisa ser um número inteiro.");
    }
  }

  static int size(String value) {
    if (value == null || value.isBlank()) {
      return DEFAULT_SIZE;
    }
    try {
      int size = Integer.parseInt(value);
      if (size < 1 || size > MAX_SIZE) {
        throw InventoryFailure.invalidQuery("O tamanho da página precisa ficar entre 1 e " + MAX_SIZE + ".");
      }
      return size;
    } catch (NumberFormatException exception) {
      throw InventoryFailure.invalidQuery("O tamanho da página precisa ser um número inteiro.");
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
      throw InventoryFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  static UUID filterUuid(String value, String name) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw InventoryFailure.invalidQuery("Filtro " + name + " inválido.");
    }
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
    throw InventoryFailure.invalidQuery("Dimensão aceita MASS, VOLUME ou COUNT.");
  }

  /** ACTIVE (padrão) = false, ARCHIVED = true, ALL = nulo. */
  static Boolean archived(String value) {
    if (value == null || value.isBlank() || "ACTIVE".equals(value)) {
      return Boolean.FALSE;
    }
    if ("ARCHIVED".equals(value)) {
      return Boolean.TRUE;
    }
    if ("ALL".equals(value)) {
      return null;
    }
    throw InventoryFailure.invalidQuery("ingredientStatus aceita ACTIVE, ARCHIVED ou ALL.");
  }

  static MovementType movementType(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    for (MovementType type : MovementType.values()) {
      if (type.name().equals(value)) {
        return type;
      }
    }
    throw InventoryFailure.invalidQuery("Tipo aceita RECEIPT, ADJUSTMENT_IN, ADJUSTMENT_OUT, LOSS, COUNT ou REVERSAL.");
  }

  static Instant instant(String value, String name) {
    if (value == null || value.isBlank()) {
      return null;
    }
    try {
      return OffsetDateTime.parse(value).toInstant();
    } catch (DateTimeParseException exception) {
      throw InventoryFailure.invalidQuery("O parâmetro " + name + " precisa ser data e hora ISO-8601 com fuso.");
    }
  }

  static String[] sort(String value) {
    if (value == null || value.isBlank()) {
      return new String[] {"name", "asc"};
    }
    String[] parts = value.split(",", -1);
    if (parts.length > 2 || (parts.length == 2 && !parts[1].equals("asc") && !parts[1].equals("desc"))) {
      throw InventoryFailure.invalidQuery("Ordenação aceita campo,asc ou campo,desc.");
    }
    return new String[] {parts[0], parts.length == 2 ? parts[1] : "asc"};
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void onlyFields(Map<String, Object> body, Set<String> allowed) {
    if (body == null || body.isEmpty()) {
      throw InventoryRuleViolation.validation("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!allowed.contains(key)) {
        throw InventoryRuleViolation.validation("Campo não permitido: " + key + ".");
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
      throw InventoryRuleViolation.quantity("A quantidade precisa ser enviada como texto decimal, por exemplo \"1.250\".");
    }
    throw InventoryRuleViolation.validation("O campo " + key + " precisa ser texto.");
  }

  static UUID uuid(Map<String, Object> body, String key) {
    String text = text(body, key);
    if (text == null) {
      return null;
    }
    try {
      return UUID.fromString(text);
    } catch (RuntimeException exception) {
      throw InventoryRuleViolation.validation("O campo " + key + " precisa ser um identificador válido.");
    }
  }

  static String decimal(BigDecimal value) {
    return value == null ? null : StockLedger.normalize(value).toPlainString();
  }

  record BalanceBody(
      UUID ingredientId, UUID unitId, String ingredientName, String ingredientCode, UUID categoryId, String categoryName,
      String ingredientStatus, String measurementDimension, String baseUnit, String canonicalUnit, String onHand,
      String reserved, String available, String onHandInBaseUnit, String lastMovementAt) {

    static BalanceBody of(BalanceView view) {
      return new BalanceBody(view.ingredientId(), view.unitId(), view.ingredientName(), view.ingredientCode(),
          view.categoryId(), view.categoryName(), view.archived() ? "ARCHIVED" : "ACTIVE", view.dimension().name(),
          view.baseUnit().name(), view.dimension().canonicalUnit().name(), decimal(view.onHand()),
          decimal(view.reserved()), decimal(view.available()),
          StockLedger.display(view.onHand(), view.baseUnit()).toPlainString(),
          view.lastMovementAt() == null ? null : view.lastMovementAt().toString());
    }
  }

  record MovementBody(
      UUID id, UUID organizationId, UUID unitId, UUID ingredientId, String ingredientName, String type, String quantity,
      String unit, String delta, String balanceAfter, String canonicalUnit, String reason, UUID reversesMovementId,
      UUID reversedByMovementId, UUID actorProfileId, String createdAt) {

    static MovementBody of(MovementView view) {
      return new MovementBody(view.id(), view.organizationId(), view.unitId(), view.ingredientId(), view.ingredientName(),
          view.type().name(), decimal(view.quantity()), view.unit().name(), decimal(view.delta()),
          decimal(view.balanceAfter()), view.dimension().canonicalUnit().name(), view.reason(),
          view.reversesMovementId(), view.reversedByMovementId(), view.actorProfileId(), view.createdAt().toString());
    }
  }

  record PageBody<T>(List<T> items, int page, int size, long totalElements, long totalPages) {

    static <S, T> PageBody<T> of(Page<S> page, Function<S, T> mapper) {
      return new PageBody<>(page.items().stream().map(mapper).toList(), page.page(), page.size(), page.totalElements(),
          page.totalPages());
    }
  }

  static <T> ResponseEntity<T> ok(T body) {
    return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body);
  }

  static <T> ResponseEntity<T> created(T body, boolean replayed) {
    var builder = ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore());
    if (replayed) {
      builder.header("Idempotent-Replayed", "true");
    }
    return builder.body(body);
  }
}
