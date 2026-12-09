package dev.emilabs.brasea.operations.ingredients.adapter.in.web;

import dev.emilabs.brasea.operations.ingredients.adapter.in.web.IngredientHttp.CategoryBody;
import dev.emilabs.brasea.operations.ingredients.adapter.in.web.IngredientHttp.PageBody;
import dev.emilabs.brasea.operations.ingredients.application.IngredientFailure;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategoryQuery;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.CategorySort;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ArchiveIngredientCategory;
import dev.emilabs.brasea.operations.ingredients.application.usecase.CreateIngredientCategory;
import dev.emilabs.brasea.operations.ingredients.application.usecase.GetIngredientCategory;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ListIngredientCategories;
import dev.emilabs.brasea.operations.ingredients.application.usecase.ReactivateIngredientCategory;
import dev.emilabs.brasea.operations.ingredients.application.usecase.UpdateIngredientCategory;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import jakarta.servlet.http.HttpServletRequest;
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
@RequestMapping("/api/v1/operations/organizations/{organizationId}/ingredient-categories")
class IngredientCategoryController {

  private static final Set<String> FIELDS = Set.of("name", "description");

  private final ListIngredientCategories list;
  private final GetIngredientCategory get;
  private final CreateIngredientCategory create;
  private final UpdateIngredientCategory update;
  private final ArchiveIngredientCategory archive;
  private final ReactivateIngredientCategory reactivate;

  IngredientCategoryController(
      ListIngredientCategories list, GetIngredientCategory get, CreateIngredientCategory create,
      UpdateIngredientCategory update, ArchiveIngredientCategory archive, ReactivateIngredientCategory reactivate) {
    this.list = list;
    this.get = get;
    this.create = create;
    this.update = update;
    this.archive = archive;
    this.reactivate = reactivate;
  }

  @GetMapping
  ResponseEntity<PageBody<CategoryBody>> list(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    String[] order = IngredientHttp.sort(sort);
    CategorySort field = switch (order[0]) {
      case "name" -> CategorySort.NAME;
      case "updatedAt" -> CategorySort.UPDATED_AT;
      default -> throw IngredientFailure.invalidQuery("Campo de ordenação não permitido.");
    };
    var query = new CategoryQuery(IngredientHttp.page(page), IngredientHttp.size(size), IngredientHttp.search(search),
        IngredientHttp.status(status), field, IngredientHttp.direction(order));
    return IngredientHttp.ok(PageBody.of(list.execute(request, query), CategoryBody::of), null);
  }

  @PostMapping
  ResponseEntity<CategoryBody> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    IngredientHttp.onlyFields(body, FIELDS, IngredientRuleViolation::category);
    var created = create.execute(request, idempotencyKey, new CreateIngredientCategory.Command(
        IngredientHttp.text(body, "name", IngredientRuleViolation::category),
        IngredientHttp.text(body, "description", IngredientRuleViolation::category)));
    return IngredientHttp.created(CategoryBody.of(created.resource()), created.resource().version(), created.replayed());
  }

  @GetMapping("/{categoryId}")
  ResponseEntity<CategoryBody> read(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = get.execute(request, IngredientHttp.resourceUuid(categoryId, IngredientFailure::categoryNotFound));
    return IngredientHttp.ok(CategoryBody.of(view), view.version());
  }

  @PatchMapping("/{categoryId}")
  ResponseEntity<CategoryBody> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    Long version = IngredientHttp.version(ifMatch);
    IngredientHttp.onlyFields(body, FIELDS, IngredientRuleViolation::category);
    var view = update.execute(request, IngredientHttp.resourceUuid(categoryId, IngredientFailure::categoryNotFound),
        version, new UpdateIngredientCategory.Command(
            IngredientHttp.text(body, "name", IngredientRuleViolation::category),
            body.containsKey("description"),
            IngredientHttp.text(body, "description", IngredientRuleViolation::category)));
    return IngredientHttp.ok(CategoryBody.of(view), view.version());
  }

  @PostMapping("/{categoryId}/archive")
  ResponseEntity<CategoryBody> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = archive.execute(request,
        IngredientHttp.resourceUuid(categoryId, IngredientFailure::categoryNotFound), IngredientHttp.version(ifMatch));
    return IngredientHttp.ok(CategoryBody.of(view), view.version());
  }

  @PostMapping("/{categoryId}/reactivate")
  ResponseEntity<CategoryBody> reactivate(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = IngredientHttp.request(jwt, organizationId, unitId, http);
    var view = reactivate.execute(request,
        IngredientHttp.resourceUuid(categoryId, IngredientFailure::categoryNotFound), IngredientHttp.version(ifMatch));
    return IngredientHttp.ok(CategoryBody.of(view), view.version());
  }
}
