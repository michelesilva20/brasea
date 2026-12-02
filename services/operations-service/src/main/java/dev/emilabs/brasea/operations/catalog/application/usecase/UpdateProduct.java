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
import dev.emilabs.brasea.operations.catalog.domain.product.ProductName;
import dev.emilabs.brasea.operations.catalog.domain.product.ProductSku;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.time.Instant;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class UpdateProduct {

  /**
   * Campos nulos mantêm o valor atual. descriptionPresent indica que a descrição veio no
   * corpo (inclusive nula, para limpar). O preço exige valor e moeda juntos.
   */
  public record Command(
      String name, String sku, UUID categoryId, boolean descriptionPresent, String description, String amount, String currency) {}

  private final CatalogAccess access;
  private final ProductStore products;
  private final CategoryStore categories;
  private final CatalogAuditLog audit;

  public UpdateProduct(CatalogAccess access, ProductStore products, CategoryStore categories, CatalogAuditLog audit) {
    this.access = access;
    this.products = products;
    this.categories = categories;
    this.audit = audit;
  }

  public ProductView execute(CatalogRequest request, UUID productId, Long expectedVersion, Command command) {
    if (expectedVersion == null) {
      throw CatalogFailure.versionRequired();
    }
    return access.manage(request, tenant -> {
      Product product = products.find(tenant.organizationId(), productId).orElseThrow(CatalogFailure::productNotFound);
      CatalogSupport.requireVersion(expectedVersion, product.version());
      var changes = new Product.Changes(
          command.name() == null ? null : new ProductName(command.name()),
          command.sku() == null ? null : new ProductSku(command.sku()),
          command.categoryId(),
          command.descriptionPresent(),
          command.description(),
          command.amount() == null && command.currency() == null ? null : Money.parse(command.amount(), command.currency()));
      if (command.categoryId() != null && !command.categoryId().equals(product.categoryId())) {
        var category = categories.find(tenant.organizationId(), command.categoryId())
            .orElseThrow(CatalogFailure::categoryNotFound);
        if (product.status() == CatalogStatus.ACTIVE) {
          category.requireAcceptsProducts();
        }
      }
      Instant now = access.now();
      var changed = product.update(changes, now);
      if (!changed.isEmpty()) {
        if (!products.update(product, expectedVersion)) {
          throw CatalogFailure.versionConflict();
        }
        audit.record(CatalogSupport.audit(tenant, "PRODUCT", product.id(), "PRODUCT_UPDATED", changed, now));
      }
      return products.view(tenant.organizationId(), productId).orElseThrow(CatalogFailure::productNotFound);
    });
  }
}
