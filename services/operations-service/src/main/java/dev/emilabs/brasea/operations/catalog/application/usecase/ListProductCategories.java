package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import org.springframework.stereotype.Component;

@Component
public class ListProductCategories {

  private final CatalogAccess access;
  private final CategoryStore categories;

  public ListProductCategories(CatalogAccess access, CategoryStore categories) {
    this.access = access;
    this.categories = categories;
  }

  public Page<CategoryView> execute(CatalogRequest request, CategoryQuery query) {
    return access.read(request, tenant -> categories.list(tenant.organizationId(), query));
  }
}
