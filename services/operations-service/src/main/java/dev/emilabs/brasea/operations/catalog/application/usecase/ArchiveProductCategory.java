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

/**
 * Arquiva a categoria somente sem produtos ativos (CATEGORY_IN_USE). Não arquiva nem exclui
 * produtos em cascata. A corrida com a associação de produtos é fechada no banco pelo gatilho
 * {@code product_categories_archive_guard} e pelo bloqueio FOR SHARE do gatilho de produtos.
 */
@Component
public class ArchiveProductCategory {

  private final CatalogAccess access;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;

  public ArchiveProductCategory(CatalogAccess access, CategoryStore categories, CatalogAuditLog audit) {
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
      var changed = category.archive(categories.countActiveProducts(tenant.organizationId(), categoryId), now);
      if (!changed.isEmpty()) {
        if (!categories.update(category, expectedVersion)) {
          throw CatalogFailure.versionConflict();
        }
        audit.record(CatalogSupport.audit(tenant, "CATEGORY", category.id(), "CATEGORY_ARCHIVED", changed, now));
      }
      return categories.view(tenant.organizationId(), categoryId).orElseThrow(CatalogFailure::categoryNotFound);
    });
  }
}
