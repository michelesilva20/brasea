package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogSupport;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogAuditLog;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import dev.emilabs.brasea.operations.catalog.domain.category.ProductCategory;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class ReactivateProductCategory {

  private final CatalogAccess access;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;

  public ReactivateProductCategory(CatalogAccess access, CategoryStore categories, CatalogAuditLog audit) {
    this.access = access;
    this.categories = categories;
    this.audit = audit;
  }

  public CategoryView execute(CatalogRequest request, UUID categoryId, Long expectedVersion) {
    if (expectedVersion == null) {
      throw CatalogFailure.versionRequired();
    }
    return access.manage(request, tenant -> {
      ProductCategory category =
          categories.find(tenant.organizationId(), categoryId).orElseThrow(CatalogFailure::categoryNotFound);
      CatalogSupport.requireVersion(expectedVersion, category.version());
      Instant now = access.now();
      var changed = category.reactivate(now);
      if (!changed.isEmpty()) {
        if (!categories.update(category, expectedVersion)) {
          throw CatalogFailure.versionConflict();
        }
        audit.record(CatalogSupport.audit(tenant, "CATEGORY", category.id(), "CATEGORY_REACTIVATED", changed, now));
      }
      return categories.view(tenant.organizationId(), categoryId).orElseThrow(CatalogFailure::categoryNotFound);
    });
  }
}
