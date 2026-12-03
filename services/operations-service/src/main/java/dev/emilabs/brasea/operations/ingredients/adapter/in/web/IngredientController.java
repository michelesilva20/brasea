package dev.emilabs.brasea.operations.ingredients.adapter.in.web;

import dev.emilabs.brasea.operations.ingredients.adapter.in.web.IngredientHttp.IngredientBody;
import dev.emilabs.brasea.operations.ingredients.adapter.in.web.IngredientHttp.PageBody;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientSort;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientSummary;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ArchiveIngredient;
import dev.emilabs.brasea.operations.ingredients.application.usecase.CreateIngredient;
import dev.emilabs.brasea.operations.ingredients.application.usecase.GetIngredient;
import dev.emilabs.brasea.operations.ingredients.application.usecase.GetIngredientSummary;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ListIngredients;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ReactivateIngredient;
import dev.emilabs.brasea.operations.ingredients.application.usecase.UpdateIngredient;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import jakarta.servlet.http.HttpServletRequest;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/operations/organizations/{organizationId}/ingredients")
class IngredientController {

  private static final Set<String> CREATE_FIELDS =
      Set.of("name", "code", "categoryId", "description", "measurementDimension", "baseUnit");
  /** measurementDimension fica fora: a dimensão é imutável depois da criação. */
  private static final Set<String> UPDATE_FIELDS = Set.of("name", "code", "categoryId", "description", "baseUnit");

  private final ListIngredients list;
  private final GetIngredient get;
  private final CreateIngredient create;
  private final UpdateIngredient update;
  private final ArchiveIngredient archive;
  private final ReactivateIngredient reactivate;
  private final GetIngredientSummary summary;

  IngredientController(
      ListIngredients list, GetIngredient get, CreateIngredient create, UpdateIngredient update, ArchiveIngredient archive,
      ReactivateIngredient reactivate, GetIngredientSummary summary) {
    this.list = list;
    this.get = get;
    this.create = create;
    this.update = update;
    this.archive = archive;
    this.reactivate = reactivate;
    this.summary = summary;
  }

  @GetMapping
  ResponseEntity<PageBody<IngredientBody>> list(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String categoryId,
      @RequestParam(required = false) String dimension,
      @RequestParam(required = false) String baseUnit,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    String[] order = IngredientHttp.sort(sort);
    IngredientSort field = switch (order[0]) {
      case "name" -> IngredientSort.NAME;
      case "code" -> IngredientSort.CODE;
      case "updatedAt" -> IngredientSort.UPDATED_AT;
      case "createdAt" -> IngredientSort.CREATED_AT;
      default -> throw IngredientFailure.invalidQuery("Campo de ordenação não permitido.");
    };
    var query = new IngredientQuery(IngredientHttp.page(page), IngredientHttp.size(size), IngredientHttp.search(search),
        IngredientHttp.optionalFilterUuid(categoryId), IngredientHttp.dimension(dimension), IngredientHttp.unit(baseUnit),
        IngredientHttp.status(status), field, IngredientHttp.direction(order));
    return IngredientHttp.ok(PageBody.of(list.execute(request, query), IngredientBody::of), null);
  }

  @GetMapping("/summary")
  ResponseEntity<Map<String, Object>> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    IngredientSummary result = summary.execute(IngredientHttp.request(jwt, organizationId, unitId, http));
    Map<String, Long> byDimension = new LinkedHashMap<>();
    result.activeByDimension().forEach((dimension, count) -> byDimension.put(dimension.name(), count));
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("totalIngredients", result.totalIngredients());
    body.put("activeIngredients", result.activeIngredients());
    body.put("archivedIngredients", result.archivedIngredients());
    body.put("activeCategories", result.activeCategories());
    body.put("activeByDimension", byDimension);
    return IngredientHttp.ok(body, null);
  }

  @PostMapping
  ResponseEntity<IngredientBody> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    IngredientHttp.onlyFields(body, CREATE_FIELDS, IngredientRuleViolation::ingredient);
    var created = create.execute(request, idempotencyKey, new CreateIngredient.Command(
        IngredientHttp.text(body, "name", IngredientRuleViolation::ingredient),
        IngredientHttp.text(body, "code", IngredientRuleViolation::ingredient),
        IngredientHttp.uuid(body, "categoryId", IngredientRuleViolation::ingredient),
        IngredientHttp.text(body, "description", IngredientRuleViolation::ingredient),
        IngredientHttp.text(body, "measurementDimension", IngredientRuleViolation::ingredient),
        IngredientHttp.text(body, "baseUnit", IngredientRuleViolation::ingredient)));
    return IngredientHttp.created(IngredientBody.of(created.resource()), created.resource().version(), created.replayed());
  }

  @GetMapping("/{ingredientId}")
  ResponseEntity<IngredientBody> read(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = get.execute(request, IngredientHttp.resourceUuid(ingredientId, IngredientFailure::ingredientNotFound));
    return IngredientHttp.ok(IngredientBody.of(view), view.version());
  }

  @PatchMapping("/{ingredientId}")
  ResponseEntity<IngredientBody> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    Long version = IngredientHttp.version(ifMatch);
    IngredientHttp.onlyFields(body, UPDATE_FIELDS, IngredientRuleViolation::ingredient);
    if (body.containsKey("name") && body.get("name") == null) {
      throw IngredientRuleViolation.ingredient("O nome do ingrediente não pode ser removido.");
    }
    if (body.containsKey("baseUnit") && body.get("baseUnit") == null) {
      throw IngredientRuleViolation.ingredient("A unidade base não pode ser removida.");
    }
    var view = update.execute(request, IngredientHttp.resourceUuid(ingredientId, IngredientFailure::ingredientNotFound),
        version, new UpdateIngredient.Command(
            IngredientHttp.text(body, "name", IngredientRuleViolation::ingredient),
            body.containsKey("code"), IngredientHttp.text(body, "code", IngredientRuleViolation::ingredient),
            body.containsKey("categoryId"), IngredientHttp.uuid(body, "categoryId", IngredientRuleViolation::ingredient),
            body.containsKey("description"), IngredientHttp.text(body, "description", IngredientRuleViolation::ingredient),
            IngredientHttp.text(body, "baseUnit", IngredientRuleViolation::ingredient)));
    return IngredientHttp.ok(IngredientBody.of(view), view.version());
  }

  @PostMapping("/{ingredientId}/archive")
  ResponseEntity<IngredientBody> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = archive.execute(request,
        IngredientHttp.resourceUuid(ingredientId, IngredientFailure::ingredientNotFound), IngredientHttp.version(ifMatch));
    return IngredientHttp.ok(IngredientBody.of(view), view.version());
  }

  @PostMapping("/{ingredientId}/reactivate")
  ResponseEntity<IngredientBody> reactivate(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String ingredientId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = reactivate.execute(request,
        IngredientHttp.resourceUuid(ingredientId, IngredientFailure::ingredientNotFound), IngredientHttp.version(ifMatch));
    return IngredientHttp.ok(IngredientBody.of(view), view.version());
  }
}
