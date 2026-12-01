package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import org.springframework.stereotype.Component;

@Component
public class ListProducts {

  private final CatalogAccess access;
  private final ProductStore products;

  public ListProducts(CatalogAccess access, ProductStore products) {
    this.access = access;
    this.products = products;
  }

  public Page<ProductView> execute(CatalogRequest request, ProductQuery query) {
    return access.read(request, tenant -> products.list(tenant.organizationId(), query));
  }
}
