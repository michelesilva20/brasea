package dev.emilabs.brasea.operations.inventory.adapter.in.web;

import dev.emilabs.brasea.operations.inventory.adapter.in.web.InventoryHttp.BalanceBody;
import dev.emilabs.brasea.operations.inventory.adapter.in.web.InventoryHttp.MovementBody;
import dev.emilabs.brasea.operations.inventory.adapter.in.web.InventoryHttp.PageBody;
import dev.emilabs.brasea.operations.inventory.application.InventoryFailure;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.BalanceSort;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.Direction;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.InventorySummary;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.MovementQuery;
import dev.emilabs.brasea.operations.inventory.application.InventoryModels.StockFilter;
import dev.emilabs.brasea.operations.inventory.application.usecase.QueryInventory;
import dev.emilabs.brasea.operations.inventory.application.usecase.RecordStockMovement;
import dev.emilabs.brasea.operations.inventory.application.usecase.ReverseStockMovement;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operations/organizations/{organizationId}/inventory")
class InventoryController {

  private static final Set<String> MOVEMENT_FIELDS = Set.of("ingredientId", "type", "quantity", "unit", "reason");
  private static final Set<String> REVERSE_FIELDS = Set.of("reason");

  private final QueryInventory query;
  private final RecordStockMovement record;
  private final ReverseStockMovement reverse;

  InventoryController(QueryInventory query, RecordStockMovement record, ReverseStockMovement reverse) {
    this.query = query;
    this.record = record;
    this.reverse = reverse;
  }

  @GetMapping("/balances")
  ResponseEntity<PageBody<BalanceBody>> balances(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String categoryId,
      @RequestParam(required = false) String dimension,
      @RequestParam(required = false) String ingredientStatus,
      @RequestParam(required = false) String stock,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = InventoryHttp.request(jwt, organizationId, unitId, http);
    String[] order = InventoryHttp.sort(sort);
    BalanceSort field = switch (order[0]) {
      case "name" -> BalanceSort.NAME;
      case "onHand" -> BalanceSort.ON_HAND;
      case "lastMovementAt" -> BalanceSort.LAST_MOVEMENT_AT;
      default -> throw InventoryFailure.invalidQuery("Campo de ordenação não permitido.");
    };
    StockFilter filter = switch (stock == null || stock.isBlank() ? "ALL" : stock) {
      case "IN_STOCK" -> StockFilter.IN_STOCK;
      case "OUT_OF_STOCK" -> StockFilter.OUT_OF_STOCK;
      case "ALL" -> StockFilter.ALL;
      default -> throw InventoryFailure.invalidQuery("stock aceita IN_STOCK, OUT_OF_STOCK ou ALL.");
    };
    var balanceQuery = new BalanceQuery(InventoryHttp.page(page), InventoryHttp.size(size), InventoryHttp.search(search),
        InventoryHttp.filterUuid(categoryId, "de categoria"), InventoryHttp.dimension(dimension),
        InventoryHttp.archived(ingredientStatus), filter, field, "desc".equals(order[1]) ? Direction.DESC : Direction.ASC);
    return InventoryHttp.ok(PageBody.of(query.balances(request, balanceQuery), BalanceBody::of));
  }

  @GetMapping("/balances/{ingredientId}")
  ResponseEntity<BalanceBody> balance(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = InventoryHttp.request(jwt, organizationId, unitId, http);
    return InventoryHttp.ok(BalanceBody.of(query.balance(request,
        InventoryHttp.resourceUuid(ingredientId, InventoryFailure::ingredientNotFound))));
  }

  @GetMapping("/summary")
  ResponseEntity<Map<String, Object>> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    InventorySummary result = query.summary(InventoryHttp.request(jwt, organizationId, unitId, http));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("activeIngredients", result.activeIngredients());
    body.put("inStock", result.inStock());
    body.put("outOfStock", result.outOfStock());
    body.put("movementsLast7Days", result.movementsLast7Days());
    body.put("lossesLast7Days", result.lossesLast7Days());
    return InventoryHttp.ok(body);
  }

  @GetMapping("/movements")
  ResponseEntity<PageBody<MovementBody>> movements(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String ingredientId,
      @RequestParam(required = false) String type,
      @RequestParam(required = false) String from,
      @RequestParam(required = false) String to,
      HttpServletRequest http) {
    var request = InventoryHttp.request(jwt, organizationId, unitId, http);
    var movementQuery = new MovementQuery(InventoryHttp.page(page), InventoryHttp.size(size),
        InventoryHttp.filterUuid(ingredientId, "de ingrediente"), InventoryHttp.movementType(type),
        InventoryHttp.instant(from, "from"), InventoryHttp.instant(to, "to"));
    return InventoryHttp.ok(PageBody.of(query.movements(request, movementQuery), MovementBody::of));
  }

  @PostMapping("/movements")
  ResponseEntity<MovementBody> record(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = InventoryHttp.request(jwt, organizationId, unitId, http);
    InventoryHttp.onlyFields(body, MOVEMENT_FIELDS);
    var created = record.execute(request, idempotencyKey, new RecordStockMovement.Command(
        InventoryHttp.uuid(body, "ingredientId"),
        InventoryHttp.text(body, "type"),
        InventoryHttp.text(body, "quantity"),
        InventoryHttp.text(body, "unit"),
        InventoryHttp.text(body, "reason")));
    return InventoryHttp.created(MovementBody.of(created.resource()), created.replayed());
  }

  @PostMapping("/movements/{movementId}/reverse")
  ResponseEntity<MovementBody> reverse(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String movementId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = InventoryHttp.request(jwt, organizationId, unitId, http);
    InventoryHttp.onlyFields(body, REVERSE_FIELDS);
    var created = reverse.execute(request, idempotencyKey,
        InventoryHttp.resourceUuid(movementId, InventoryFailure::movementNotFound), InventoryHttp.text(body, "reason"));
    return InventoryHttp.created(MovementBody.of(created.resource()), created.replayed());
  }
}
