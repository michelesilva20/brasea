package dev.emilabs.brasea.operations.costing.adapter.in.web;

import dev.emilabs.brasea.operations.costing.application.CostFailure;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostRequest;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.MenuItemCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.Page;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostView;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeItem;
import dev.emilabs.brasea.operations.costing.domain.CostRuleViolation;
import dev.emilabs.brasea.operations.costing.domain.CostSheet;
import dev.emilabs.brasea.operations.costing.domain.ExactAmount;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.web.CorrelationIdFilter;
import jakarta.servlet.http.HttpServletRequest;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jwt.Jwt;

/** Leitura defensiva de parâmetros e corpo, e montagem das respostas HTTP de custo. */
final class CostHttp {

  static final int MAX_SIZE = 100;
  static final int MAX_SEARCH = 100;
  private static final int TOTAL_SCALE = 2;
  private static final int FINE_SCALE = 4;
  private static final Set<String> ENTRY_FIELDS = Set.of("amount", "currency", "quantity", "unit");

  private CostHttp() {}

  static CostRequest request(Jwt jwt, String organizationId, String unitId, HttpServletRequest http) {
    Object correlation = http.getAttribute(CorrelationIdFilter.HEADER);
    return new CostRequest(
        jwt.getTokenValue(),
        tenantUuid(organizationId),
        unitId == null || unitId.isBlank() ? null : tenantUuid(unitId),
        correlation instanceof String text ? text : null);
  }

  private static UUID tenantUuid(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw AuthorizationFailure.contextInvalid();
    }
  }

  /** Identificador malformado responde como não encontrado, sem distinguir. */
  static UUID ingredientId(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw CostFailure.ingredientNotFound();
    }
  }

  static UUID recipeId(String value) {
    try {
      return UUID.fromString(value);
    } catch (RuntimeException exception) {
      throw CostFailure.recipeNotFound();
    }
  }

  static int page(String value) {
    return integer(value, 0, 0, 100_000, "A página");
  }

  static int size(String value) {
    return integer(value, 20, 1, MAX_SIZE, "O tamanho da página");
  }

  private static int integer(String value, int fallback, int min, int max, String field) {
    if (value == null || value.isBlank()) {
      return fallback;
    }
    try {
      int number = Integer.parseInt(value);
      if (number >= min && number <= max) {
        return number;
      }
    } catch (NumberFormatException exception) {
      // Cai na mesma recusa abaixo.
    }
    throw CostFailure.invalidQuery(field + " precisa ser um inteiro entre " + min + " e " + max + ".");
  }

  static String search(String value) {
    if (value == null || value.isBlank()) {
      return null;
    }
    String trimmed = value.strip();
    if (trimmed.length() > MAX_SEARCH || trimmed.codePoints().anyMatch(Character::isISOControl)) {
      throw CostFailure.invalidQuery("A busca aceita até " + MAX_SEARCH + " caracteres.");
    }
    return trimmed;
  }

  /** Filtro de dois estados: {@code yes} = verdadeiro, {@code no} = falso, ALL = nulo. */
  static Boolean filter(String value, String fallback, String yes, String no, String field) {
    String chosen = value == null || value.isBlank() ? fallback : value;
    if (yes.equals(chosen)) {
      return Boolean.TRUE;
    }
    if (no.equals(chosen)) {
      return Boolean.FALSE;
    }
    if ("ALL".equals(chosen)) {
      return null;
    }
    throw CostFailure.invalidQuery(field + " aceita " + yes + ", " + no + " ou ALL.");
  }

  /** Campo e direção; campo fora da lista é recusado. */
  static String[] sort(String value, Set<String> allowed) {
    String[] parts = (value == null || value.isBlank() ? "name,asc" : value).split(",", -1);
    String direction = parts.length == 2 ? parts[1] : "asc";
    if (parts.length > 2 || !allowed.contains(parts[0]) || !(direction.equals("asc") || direction.equals("desc"))) {
      throw CostFailure.invalidQuery("Ordenação não permitida.");
    }
    return new String[] {parts[0], direction};
  }

  /** Recusa campos fora da lista permitida (proteção contra mass assignment). */
  static void entryFields(Map<String, Object> body) {
    if (body == null || body.isEmpty()) {
      throw CostRuleViolation.validation("O corpo da requisição está vazio.");
    }
    for (String key : body.keySet()) {
      if (!ENTRY_FIELDS.contains(key)) {
        throw CostRuleViolation.validation("Campo não permitido: " + key + ".");
      }
    }
  }

  static String text(Map<String, Object> body, String key) {
    Object value = body.get(key);
    if (value == null || value instanceof String) {
      return (String) value;
    }
    String message = "O campo " + key + " precisa ser enviado como texto, por exemplo \"28.90\".";
    throw switch (key) {
      case "amount" -> CostRuleViolation.amount(message);
      case "quantity" -> CostRuleViolation.quantity(message);
      default -> CostRuleViolation.validation(message);
    };
  }

  private static String total(ExactAmount value) {
    return value == null ? null : value.rounded(TOTAL_SCALE).toPlainString();
  }

  private static String fine(ExactAmount value) {
    return value == null ? null : value.rounded(FINE_SCALE).toPlainString();
  }

  /** Por porção ou unidade o valor é de venda: centavos. Por massa ou volume, mais casas. */
  private static String perYieldUnit(RecipeCostView view) {
    ExactAmount value = view.sheet().perYieldUnit();
    return view.recipe().soldByYieldUnit() ? total(value) : fine(value);
  }

  private static String quantity(BigDecimal value) {
    return ReferenceCost.normalize(value).toPlainString();
  }

  private static String status(boolean archived) {
    return archived ? "ARCHIVED" : "ACTIVE";
  }

  record EntryBody(
      UUID ingredientId, int number, String amount, String currency, String quantity, String unit, String recordedAt,
      UUID recordedByProfileId) {

    static EntryBody of(CostEntry entry) {
      return entry == null ? null : new EntryBody(entry.ingredientId(), entry.number(),
          entry.cost().amount().toPlainString(), ReferenceCost.CURRENCY, CostHttp.quantity(entry.cost().quantity()),
          entry.cost().unit().name(), entry.recordedAt().toString(), entry.recordedBy());
    }
  }

  record IngredientCostBody(
      UUID ingredientId, String ingredientName, String ingredientCode, String ingredientStatus,
      String measurementDimension, String baseUnit, EntryBody currentCost, String costPerBaseUnit) {

    static IngredientCostBody of(IngredientCostView view) {
      return new IngredientCostBody(view.ingredientId(), view.name(), view.code(), status(view.archived()),
          view.dimension().name(), view.baseUnit().name(), EntryBody.of(view.current()), fine(view.costPerBaseUnit()));
    }
  }

  record YieldBody(String quantity, String unit) {}

  record ComparisonBody(String price, String costPercent, String grossMargin) {
    static ComparisonBody of(CostSheet.PriceComparison comparison) {
      return comparison == null ? null : new ComparisonBody(comparison.price().setScale(TOTAL_SCALE).toPlainString(),
          total(comparison.costPercent()), total(comparison.grossMargin()));
    }
  }

  /** Custo de um item do cardápio da unidade (ENG-019): custo por porção e margem sobre o preço efetivo. */
  record MenuItemCostBody(
      UUID menuItemId, UUID productId, String productName, UUID recipeId, String status, int missingItems,
      String costPerPortion, ComparisonBody priceComparison) {

    static MenuItemCostBody of(MenuItemCostView view) {
      var item = view.item();
      var sheet = view.sheet();
      return new MenuItemCostBody(item.menuItemId(), item.productId(), item.productName(), item.recipeId(),
          view.status().name(), view.missingItems(), sheet == null ? null : total(sheet.perYieldUnit()),
          sheet == null ? null : ComparisonBody.of(sheet.comparison()));
    }
  }

  record MenuItemCostListBody(UUID unitId, List<MenuItemCostBody> items) {}

  record RecipeCostItemBody(
      UUID ingredientId, String ingredientName, String ingredientStatus, String quantity, String unit,
      EntryBody reference, String cost) {

    static RecipeCostItemBody of(RecipeItem item) {
      return new RecipeCostItemBody(item.ingredientId(), item.ingredientName(), status(item.ingredientArchived()),
          CostHttp.quantity(item.quantity()), item.unit().name(), EntryBody.of(item.reference()), fine(item.cost()));
    }
  }

  record RecipeCostLineBody(
      UUID recipeId, String recipeName, String recipeStatus, Integer versionNumber, UUID productId, String productName,
      String currency, YieldBody yield, String coverage, String total, int missingItems,
      String costPerYieldUnit, ComparisonBody priceComparison) {

    static RecipeCostLineBody of(RecipeCostView view) {
      var head = view.recipe();
      var sheet = view.sheet();
      return new RecipeCostLineBody(head.id(), head.name(), status(head.archived()), head.versionNumber(),
          head.productId(), head.productName(), ReferenceCost.CURRENCY,
          head.yieldQuantity() == null ? null : new YieldBody(CostHttp.quantity(head.yieldQuantity()), head.yieldUnit()),
          sheet.coverage().name(), CostHttp.total(sheet.total()), sheet.missingItems(),
          perYieldUnit(view), ComparisonBody.of(sheet.comparison()));
    }
  }

  record RecipeCostBody(
      UUID recipeId, String recipeName, String recipeStatus, Integer versionNumber, UUID productId, String productName,
      String currency, YieldBody yield, String coverage, String total, int missingItems,
      String costPerYieldUnit, ComparisonBody priceComparison, List<RecipeCostItemBody> items) {

    static RecipeCostBody of(RecipeCostView view) {
      var line = RecipeCostLineBody.of(view);
      return new RecipeCostBody(line.recipeId(), line.recipeName(), line.recipeStatus(), line.versionNumber(),
          line.productId(), line.productName(), line.currency(), line.yield(), line.coverage(), line.total(),
          line.missingItems(), line.costPerYieldUnit(), line.priceComparison(),
          view.items().stream().map(RecipeCostItemBody::of).toList());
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
