package dev.emilabs.brasea.operations.catalog.application.port;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.AuditEntry;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogSummary;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CategoryView;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.Page;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductQuery;
import dev.emilabs.brasea.operations.catalog.application.CatalogModels.ProductView;
import dev.emilabs.brasea.operations.catalog.domain.category.ProductCategory;
import dev.emilabs.brasea.operations.catalog.domain.product.Product;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Portas de saída do catálogo. Todas executam dentro da transação aberta pelo caso de uso,
 * depois que o contexto autorizado foi estabelecido. As consultas filtram a organização
 * explicitamente e o RLS repete o filtro no banco.
 */
public final class CatalogPorts {

  private CatalogPorts() {}

  public interface CategoryStore {
    void insert(ProductCategory category);

    Optional<ProductCategory> find(UUID organizationId, UUID id);

    /** Devolve false quando a versão esperada não confere (outra alteração chegou antes). */
    boolean update(ProductCategory category, long expectedVersion);

    long countActiveProducts(UUID organizationId, UUID categoryId);

    Optional<CategoryView> view(UUID organizationId, UUID id);

    Page<CategoryView> list(UUID organizationId, CategoryQuery query);
  }

  public interface ProductStore {
    void insert(Product product);

    Optional<Product> find(UUID organizationId, UUID id);

    boolean update(Product product, long expectedVersion);

    Optional<ProductView> view(UUID organizationId, UUID id);

    Page<ProductView> list(UUID organizationId, ProductQuery query);

    CatalogSummary summary(UUID organizationId);
  }

  public interface CatalogAuditLog {
    void record(AuditEntry entry);
  }

  public interface CatalogIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID resourceId) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId, int status);
  }
}
