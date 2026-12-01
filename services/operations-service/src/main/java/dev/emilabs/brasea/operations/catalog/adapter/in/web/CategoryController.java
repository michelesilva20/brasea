package dev.emilabs.brasea.operations.catalog.adapter.in.web;

import dev.emilabs.brasea.operations.catalog.adapter.in.web.CatalogHttp.CategoryBody;
import dev.emilabs.brasea.operations.catalog.adapter.in.web.CatalogHttp.PageBody;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategorySort;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Direction;
import dev.emilabs.brasea.operations.catalog.application.usecase.ArchiveProductCategory;
import dev.emilabs.brasea.operations.catalog.application.usecase.CreateProductCategory;
import dev.emilabs.brasea.operations.catalog.application.usecase.GetProductCategory;
import dev.emilabs.brasea.operations.catalog.application.usecase.ListProductCategories;
import dev.emilabs.brasea.operations.catalog.application.usecase.ReactivateProductCategory;
import dev.emilabs.brasea.operations.catalog.application.usecase.UpdateProductCategory;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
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
@RequestMapping("/api/v1/operations/organizations/{organizationId}/categories")
class CategoryController {

  private static final Set<String> FIELDS = Set.of("name", "description");

  private final ListProductCategories list;
  private final GetProductCategory get;
  private final CreateProductCategory create;
  private final UpdateProductCategory update;
  private final ArchiveProductCategory archive;
  private final ReactivateProductCategory reactivate;

  CategoryController(
      ListProductCategories list, GetProductCategory get, CreateProductCategory create, UpdateProductCategory update,
      ArchiveProductCategory archive, ReactivateProductCategory reactivate) {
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
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    String[] order = ProductController.sort(sort);
    CategorySort field = switch (order[0]) {
      case "name" -> CategorySort.NAME;
      case "updatedAt" -> CategorySort.UPDATED_AT;
      default -> throw CatalogFailure.invalidQuery("Campo de ordenação não permitido.");
    };
    var query = new CategoryQuery(CatalogHttp.page(page), CatalogHttp.size(size), CatalogHttp.search(search),
        CatalogHttp.status(status), field, "desc".equals(order[1]) ? Direction.DESC : Direction.ASC);
    return CatalogHttp.ok(PageBody.of(list.execute(request, query), CategoryBody::of), null);
  }

  @PostMapping
  ResponseEntity<CategoryBody> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    CatalogHttp.onlyFields(body, FIELDS, CatalogRuleViolation::category);
    var created = create.execute(request, idempotencyKey, new CreateProductCategory.Command(
        CatalogHttp.text(body, "name", CatalogRuleViolation::category),
        CatalogHttp.text(body, "description", CatalogRuleViolation::category)));
    return CatalogHttp.created(CategoryBody.of(created.resource()), created.resource().version(), created.replayed());
  }

  @GetMapping("/{categoryId}")
  ResponseEntity<CategoryBody> read(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var view = get.execute(CatalogHttp.request(jwt, organizationId, unitId, http),
        CatalogHttp.resourceUuid(categoryId, ignored -> CatalogFailure.categoryNotFound()));
    return CatalogHttp.ok(CategoryBody.of(view), view.version());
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
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    Long version = CatalogHttp.version(ifMatch);
    CatalogHttp.onlyFields(body, FIELDS, CatalogRuleViolation::category);
    var view = update.execute(request, CatalogHttp.resourceUuid(categoryId, ignored -> CatalogFailure.categoryNotFound()),
        version, new UpdateProductCategory.Command(
            CatalogHttp.text(body, "name", CatalogRuleViolation::category),
            body.containsKey("description"),
            CatalogHttp.text(body, "description", CatalogRuleViolation::category)));
    return CatalogHttp.ok(CategoryBody.of(view), view.version());
  }

  @PostMapping("/{categoryId}/archive")
  ResponseEntity<CategoryBody> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var view = archive.execute(CatalogHttp.request(jwt, organizationId, unitId, http),
        CatalogHttp.resourceUuid(categoryId, ignored -> CatalogFailure.categoryNotFound()), CatalogHttp.version(ifMatch));
    return CatalogHttp.ok(CategoryBody.of(view), view.version());
  }

  @PostMapping("/{categoryId}/reactivate")
  ResponseEntity<CategoryBody> reactivate(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String categoryId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var view = reactivate.execute(CatalogHttp.request(jwt, organizationId, unitId, http),
        CatalogHttp.resourceUuid(categoryId, ignored -> CatalogFailure.categoryNotFound()), CatalogHttp.version(ifMatch));
    return CatalogHttp.ok(CategoryBody.of(view), view.version());
  }
}
