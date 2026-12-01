package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Created;
import dev.emilabs.brasea.operations.catalog.application.CatalogSupport;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogAuditLog;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogIdempotency;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import dev.emilabs.brasea.operations.catalog.domain.category.CategoryName;
import dev.emilabs.brasea.operations.catalog.domain.category.ProductCategory;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class CreateProductCategory {

  public static final String OPERATION = "CREATE_CATEGORY";

  public record Command(String name, String description) {}

  private final CatalogAccess access;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;
  private final CatalogIdempotency idempotency;

  public CreateProductCategory(
      CatalogAccess access, CategoryStore categories, CatalogAuditLog audit, CatalogIdempotency idempotency) {
    this.access = access;
    this.categories = categories;
    this.audit = audit;
    this.idempotency = idempotency;
  }

  public Created<CategoryView> execute(CatalogRequest request, String idempotencyKey, Command command) {
    String key = CatalogSupport.requireIdempotencyKey(idempotencyKey);
    return access.manage(request, tenant -> {
      CategoryName name = new CategoryName(command.name());
      String description = CatalogText.description(command.description(), CatalogRuleViolation::category);
      String hash = CatalogSupport.canonicalHash(OPERATION, name.value(), description);
      Instant now = access.now();
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof CatalogIdempotency.Mismatch) {
        throw CatalogFailure.idempotencyConflict();
      }
      if (claim instanceof CatalogIdempotency.Replay replay) {
        CategoryView view = categories.view(tenant.organizationId(), replay.resourceId())
            .orElseThrow(CatalogFailure::idempotencyConflict);
        return new Created<>(view, true);
      }
      ProductCategory category = ProductCategory.create(UUID.randomUUID(), tenant.organizationId(), name, description, now);
      categories.insert(category);
      var fields = new LinkedHashSet<>(List.of("name", "status"));
      if (description != null) {
        fields.add("description");
      }
      audit.record(CatalogSupport.audit(tenant, "CATEGORY", category.id(), "CATEGORY_CREATED", fields, now));
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, category.id(), 201);
      return new Created<>(categories.view(tenant.organizationId(), category.id()).orElseThrow(), false);
    });
  }
}
