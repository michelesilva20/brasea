package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogFailure;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.CategoryStore;
import java.util.UUID;
import org.springframework.stereotype.Component;

@Component
public class GetProductCategory {

  private final CatalogAccess access;
  private final CategoryStore categories;

  public GetProductCategory(CatalogAccess access, CategoryStore categories) {
    this.access = access;
    this.categories = categories;
  }

  public CategoryView execute(CatalogRequest request, UUID categoryId) {
    return access.read(request, tenant ->
        categories.view(tenant.organizationId(), categoryId).orElseThrow(CatalogFailure::categoryNotFound));
  }
}
