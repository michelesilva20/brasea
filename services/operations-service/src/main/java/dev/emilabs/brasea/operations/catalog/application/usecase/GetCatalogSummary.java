package dev.emilabs.brasea.operations.catalog.application.usecase;

import dev.emilabs.brasea.operations.catalog.application.CatalogAccess;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogSummary;
import dev.emilabs.brasea.operations.catalog.application.port.CatalogPorts.ProductStore;
import org.springframework.stereotype.Component;

/** Indicadores reais do catálogo calculados no banco (contagem agregada, sem carregar linhas). */
@Component
public class GetCatalogSummary {

  private final CatalogAccess access;
  private final ProductStore products;

  public GetCatalogSummary(CatalogAccess access, ProductStore products) {
    this.access = access;
    this.products = products;
  }

  public CatalogSummary execute(CatalogRequest request) {
    return access.read(request, tenant -> products.summary(tenant.organizationId()));
  }
}
