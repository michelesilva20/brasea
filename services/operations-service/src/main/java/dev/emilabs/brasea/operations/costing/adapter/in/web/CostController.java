package dev.emilabs.brasea.operations.costing.adapter.in.web;

import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.EntryBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.IngredientCostBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.MenuItemCostBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.MenuItemCostListBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.PageBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.RecipeCostBody;
import dev.emilabs.brasea.operations.costing.adapter.in.web.CostHttp.RecipeCostLineBody;
import dev.emilabs.brasea.operations.costing.application.CostFailure;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostSummary;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientCostQuery;
import dev.emilabs.brasea.operations.costing.application.CostModels.IngredientSort;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeContentKind;
import dev.emilabs.brasea.operations.costing.application.CostModels.RecipeCostQuery;
import dev.emilabs.brasea.operations.costing.application.usecase.QueryCosts;
import dev.emilabs.brasea.operations.costing.application.usecase.RecordIngredientCost;
import jakarta.servlet.http.HttpServletRequest;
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

/** Custo de ingredientes e de fichas técnicas. Contrato: contracts/openapi/costs.v1.yaml. */
@RestController
@RequestMapping("/api/v1/operations/organizations/{organizationId}")
class CostController {

  private final QueryCosts query;
  private final RecordIngredientCost record;

  CostController(QueryCosts query, RecordIngredientCost record) {
    this.query = query;
    this.record = record;
  }

  @GetMapping("/ingredient-costs")
  ResponseEntity<PageBody<IngredientCostBody>> ingredients(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String cost,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = CostHttp.request(jwt, organizationId, unitId, http);
    String[] order = CostHttp.sort(sort, Set.of("name", "recordedAt"));
    var result = query.ingredients(request, new IngredientCostQuery(CostHttp.page(page), CostHttp.size(size),
        CostHttp.search(search), CostHttp.filter(status, "ACTIVE", "ARCHIVED", "ACTIVE", "Status"),
        CostHttp.filter(cost, "ALL", "WITH", "WITHOUT", "Custo"),
        order[0].equals("name") ? IngredientSort.NAME : IngredientSort.RECORDED_AT, order[1].equals("desc")));
    return CostHttp.ok(PageBody.of(result, IngredientCostBody::of));
  }

  @GetMapping("/ingredient-costs/summary")
  ResponseEntity<CostSummary> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    return CostHttp.ok(query.summary(CostHttp.request(jwt, organizationId, unitId, http)));
  }

  @GetMapping("/ingredient-costs/{ingredientId}/entries")
  ResponseEntity<PageBody<EntryBody>> entries(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      HttpServletRequest http) {
    var result = query.entries(CostHttp.request(jwt, organizationId, unitId, http), CostHttp.ingredientId(ingredientId),
        CostHttp.page(page), CostHttp.size(size));
    return CostHttp.ok(PageBody.of(result, EntryBody::of));
  }

  @PostMapping("/ingredient-costs/{ingredientId}/entries")
  ResponseEntity<EntryBody> recordCost(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = CostHttp.request(jwt, organizationId, unitId, http);
    CostHttp.entryFields(body);
    var recorded = record.execute(request, CostHttp.ingredientId(ingredientId), idempotencyKey,
        new RecordIngredientCost.Command(CostHttp.text(body, "amount"), CostHttp.text(body, "currency"),
            CostHttp.text(body, "quantity"), CostHttp.text(body, "unit")));
    return CostHttp.created(EntryBody.of(recorded.entry()), recorded.replayed());
  }

  @GetMapping("/recipe-costs")
  ResponseEntity<PageBody<RecipeCostLineBody>> recipes(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String coverage,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = CostHttp.request(jwt, organizationId, unitId, http);
    String[] order = CostHttp.sort(sort, Set.of("name"));
    var result = query.recipes(request, new RecipeCostQuery(CostHttp.page(page), CostHttp.size(size),
        CostHttp.search(search), CostHttp.filter(coverage, "ALL", "COMPLETE", "INCOMPLETE", "Cobertura"),
        order[1].equals("desc")));
    return CostHttp.ok(PageBody.of(result, RecipeCostLineBody::of));
  }

  @GetMapping("/recipe-costs/{recipeId}")
  ResponseEntity<RecipeCostBody> recipe(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String recipeId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String content,
      HttpServletRequest http) {
    var request = CostHttp.request(jwt, organizationId, unitId, http);
    RecipeContentKind kind = switch (content == null || content.isBlank() ? "PUBLISHED" : content) {
      case "PUBLISHED" -> RecipeContentKind.PUBLISHED;
      case "DRAFT" -> RecipeContentKind.DRAFT;
      default -> throw CostFailure.invalidQuery("Conteúdo aceita PUBLISHED ou DRAFT.");
    };
    return CostHttp.ok(RecipeCostBody.of(query.recipe(request, CostHttp.recipeId(recipeId), kind)));
  }

  @GetMapping("/menu-item-costs")
  ResponseEntity<MenuItemCostListBody> menuItems(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = CostHttp.request(jwt, organizationId, unitId, http);
    var items = query.menuItems(request).stream().map(MenuItemCostBody::of).toList();
    return CostHttp.ok(new MenuItemCostListBody(request.unitId(), items));
  }
}
