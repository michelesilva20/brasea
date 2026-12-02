package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class GetProduct {

  private final CatalogAccess access;
  private final ProductStore products;

  public GetProduct(CatalogAccess access, ProductStore products) {
    this.access = access;
    this.products = products;
  }

  public ProductView execute(CatalogRequest request, UUID productId) {
    return access.read(request, tenant ->
        products.view(tenant.organizationId(), productId).orElseThrow(CatalogFailure::productNotFound));
  }
}
