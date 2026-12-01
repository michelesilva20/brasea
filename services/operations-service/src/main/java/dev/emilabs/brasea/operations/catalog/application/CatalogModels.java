package dev.emilabs.brasea.operations.catalog.application;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Modelos de leitura e consulta do catálogo. Separados dos DTOs HTTP. */
public final class CatalogModels {

  private CatalogModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record CatalogRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  public record ProductView(
      UUID id, UUID organizationId, UUID categoryId, String categoryName, String name, String description,
      String sku, String basePriceAmount, String basePriceCurrency, CatalogStatus status,
      Instant createdAt, Instant updatedAt, long version) {}

  public record CategoryView(
      UUID id, UUID organizationId, String name, String description, CatalogStatus status,
      long activeProductCount, Instant createdAt, Instant updatedAt, long version) {}

  public record CatalogSummary(long totalProducts, long activeProducts, long archivedProducts, long activeCategories) {}

  public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long totalPages() {
      return totalElements == 0 ? 0 : (totalElements + size - 1) / size;
    }
  }

  public record Created<T>(T resource, boolean replayed) {}

  public enum Direction { ASC, DESC }

  public enum ProductSort { NAME, SKU, BASE_PRICE, UPDATED_AT, CREATED_AT }

  public enum CategorySort { NAME, UPDATED_AT }

  /** status nulo = todos. */
  public record ProductQuery(
      int page, int size, String search, UUID categoryId, CatalogStatus status, ProductSort sort, Direction direction) {}

  public record CategoryQuery(int page, int size, String search, CatalogStatus status, CategorySort sort, Direction direction) {}

  public record AuditEntry(
      UUID organizationId, UUID actorProfileId, String entityType, UUID entityId, String action,
      List<String> changedFields, String correlationId, Instant occurredAt) {}
}
