package dev.emilabs.brasea.operations.catalog.adapter.in.web;

import dev.emilabs.brasea.operations.catalog.adapter.in.web.CatalogHttp.PageBody;
import dev.emilabs.brasea.operations.catalog.adapter.in.web.CatalogHttp.ProductBody;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogSummary;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Direction;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductSort;
import dev.emilabs.brasea.operations.catalog.application.usecase.ArchiveProduct;
import dev.emilabs.brasea.operations.catalog.application.usecase.CreateProduct;
import dev.emilabs.brasea.operations.catalog.application.usecase.GetCatalogSummary;
import dev.emilabs.brasea.operations.catalog.application.usecase.GetProduct;
import dev.emilabs.brasea.operations.catalog.application.usecase.ListProducts;
import dev.emilabs.brasea.operations.catalog.application.usecase.ReactivateProduct;
import dev.emilabs.brasea.operations.catalog.application.usecase.UpdateProduct;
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
@RequestMapping("/api/v1/operations/organizations/{organizationId}")
class ProductController {

  private static final Set<String> CREATE_FIELDS = Set.of("name", "sku", "categoryId", "description", "basePrice");
  private static final Set<String> PRICE_FIELDS = Set.of("amount", "currency");

  private final ListProducts list;
  private final GetProduct get;
  private final CreateProduct create;
  private final UpdateProduct update;
  private final ArchiveProduct archive;
  private final ReactivateProduct reactivate;
  private final GetCatalogSummary summary;

  ProductController(
      ListProducts list, GetProduct get, CreateProduct create, UpdateProduct update, ArchiveProduct archive,
      ReactivateProduct reactivate, GetCatalogSummary summary) {
    this.list = list;
    this.get = get;
    this.create = create;
    this.update = update;
    this.archive = archive;
    this.reactivate = reactivate;
    this.summary = summary;
  }

  @GetMapping("/products")
  ResponseEntity<PageBody<ProductBody>> list(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestParam(required = false) String page,
      @RequestParam(required = false) String size,
      @RequestParam(required = false) String search,
      @RequestParam(required = false) String categoryId,
      @RequestParam(required = false) String status,
      @RequestParam(required = false) String sort,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    String[] order = sort(sort);
    var query = new ProductQuery(
        CatalogHttp.page(page), CatalogHttp.size(size), CatalogHttp.search(search), CatalogHttp.optionalFilterUuid(categoryId),
        CatalogHttp.status(status), productSort(order[0]), "desc".equals(order[1]) ? Direction.DESC : Direction.ASC);
    return CatalogHttp.ok(PageBody.of(list.execute(request, query), ProductBody::of), null);
  }

  @GetMapping("/catalog/summary")
  ResponseEntity<CatalogSummary> summary(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    return CatalogHttp.ok(summary.execute(CatalogHttp.request(jwt, organizationId, unitId, http)), null);
  }

  @PostMapping("/products")
  ResponseEntity<ProductBody> create(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    CatalogHttp.onlyFields(body, CREATE_FIELDS, CatalogRuleViolation::product);
    Map<String, Object> price = price(body, true);
    var created = create.execute(request, idempotencyKey, new CreateProduct.Command(
        CatalogHttp.text(body, "name", CatalogRuleViolation::product),
        CatalogHttp.text(body, "sku", CatalogRuleViolation::product),
        CatalogHttp.uuid(body, "categoryId", CatalogRuleViolation::product),
        CatalogHttp.text(body, "description", CatalogRuleViolation::product),
        CatalogHttp.text(price, "amount", CatalogRuleViolation::product),
        CatalogHttp.text(price, "currency", CatalogRuleViolation::product)));
    return CatalogHttp.created(ProductBody.of(created.resource()), created.resource().version(), created.replayed());
  }

  @GetMapping("/products/{productId}")
  ResponseEntity<ProductBody> read(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String productId,
      @RequestParam(required = false) String unitId,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    var view = get.execute(request, CatalogHttp.resourceUuid(productId, ignored -> CatalogFailure.productNotFound()));
    return CatalogHttp.ok(ProductBody.of(view), view.version());
  }

  @PatchMapping("/products/{productId}")
  ResponseEntity<ProductBody> patch(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String productId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      @RequestBody(required = false) Map<String, Object> body,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    Long version = CatalogHttp.version(ifMatch);
    CatalogHttp.onlyFields(body, CREATE_FIELDS, CatalogRuleViolation::product);
    Map<String, Object> price = price(body, false);
    var view = update.execute(request, CatalogHttp.resourceUuid(productId, ignored -> CatalogFailure.productNotFound()), version,
        new UpdateProduct.Command(
            CatalogHttp.text(body, "name", CatalogRuleViolation::product),
            CatalogHttp.text(body, "sku", CatalogRuleViolation::product),
            CatalogHttp.uuid(body, "categoryId", CatalogRuleViolation::product),
            body.containsKey("description"),
            CatalogHttp.text(body, "description", CatalogRuleViolation::product),
            price == null ? null : CatalogHttp.text(price, "amount", CatalogRuleViolation::product),
            price == null ? null : CatalogHttp.text(price, "currency", CatalogRuleViolation::product)));
    return CatalogHttp.ok(ProductBody.of(view), view.version());
  }

  @PostMapping("/products/{productId}/archive")
  ResponseEntity<ProductBody> archive(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String productId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    var view = archive.execute(
        request, CatalogHttp.resourceUuid(productId, ignored -> CatalogFailure.productNotFound()), CatalogHttp.version(ifMatch));
    return CatalogHttp.ok(ProductBody.of(view), view.version());
  }

  @PostMapping("/products/{productId}/reactivate")
  ResponseEntity<ProductBody> reactivate(
      @AuthenticationPrincipal Jwt jwt,
      @PathVariable String organizationId,
      @PathVariable String productId,
      @RequestParam(required = false) String unitId,
      @RequestHeader(value = "If-Match", required = false) String ifMatch,
      HttpServletRequest http) {
    var request = CatalogHttp.request(jwt, organizationId, unitId, http);
    var view = reactivate.execute(
        request, CatalogHttp.resourceUuid(productId, ignored -> CatalogFailure.productNotFound()), CatalogHttp.version(ifMatch));
    return CatalogHttp.ok(ProductBody.of(view), view.version());
  }

  private static Map<String, Object> price(Map<String, Object> body, boolean required) {
    Map<String, Object> price = CatalogHttp.object(body, "basePrice", CatalogRuleViolation::product);
    if (price == null) {
      if (required) {
        throw CatalogRuleViolation.product("Informe o preço base.");
      }
      return null;
    }
    CatalogHttp.onlyFields(price, PRICE_FIELDS, CatalogRuleViolation::product);
    return price;
  }

  static String[] sort(String value) {
    if (value == null || value.isBlank()) {
      return new String[] {"name", "asc"};
    }
    String[] parts = value.split(",", -1);
    if (parts.length > 2 || (parts.length == 2 && !parts[1].equals("asc") && !parts[1].equals("desc"))) {
      throw CatalogFailure.invalidQuery("Ordenação aceita campo,asc ou campo,desc.");
    }
    return new String[] {parts[0], parts.length == 2 ? parts[1] : "asc"};
  }

  private static ProductSort productSort(String field) {
    return switch (field) {
      case "name" -> ProductSort.NAME;
      case "sku" -> ProductSort.SKU;
      case "basePrice" -> ProductSort.BASE_PRICE;
      case "updatedAt" -> ProductSort.UPDATED_AT;
      case "createdAt" -> ProductSort.CREATED_AT;
      default -> throw CatalogFailure.invalidQuery("Campo de ordenação não permitido.");
    };
  }
}
