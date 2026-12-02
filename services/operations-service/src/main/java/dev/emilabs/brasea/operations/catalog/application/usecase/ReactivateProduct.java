package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.application.CatalogSupport;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CatalogAuditLog;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import dev.emilabs.brasea.operations.catalog.domain.product.Product;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reativa o produto somente se a categoria atual estiver ativa (CATEGORY_ARCHIVED). */
@Component
public class ReactivateProduct {

  private final CatalogAccess access;
  private final ProductStore products;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;

  public ReactivateProduct(CatalogAccess access, ProductStore products, CategoryStore categories, CatalogAuditLog audit) {
    this.access = access;
    this.products = products;
    this.categories = categories;
    this.audit = audit;
  }

  public ProductView execute(CatalogRequest request, UUID productId, Long expectedVersion) {
    if (expectedVersion == null) {
      throw CatalogFailure.versionRequired();
    }
    return access.manage(request, tenant -> {
      Product product = products.find(tenant.organizationId(), productId).orElseThrow(CatalogFailure::productNotFound);
      CatalogSupport.requireVersion(expectedVersion, product.version());
      Instant now = access.now();
      var changed = product.reactivate(now);
      if (!changed.isEmpty()) {
        categories.find(tenant.organizationId(), product.categoryId())
            .orElseThrow(CatalogFailure::categoryNotFound)
            .requireAcceptsProducts();
        if (!products.update(product, expectedVersion)) {
          throw CatalogFailure.versionConflict();
        }
        audit.record(CatalogSupport.audit(tenant, "PRODUCT", product.id(), "PRODUCT_REACTIVATED", changed, now));
      }
      return products.view(tenant.organizationId(), productId).orElseThrow(CatalogFailure::productNotFound);
    });
  }
}
