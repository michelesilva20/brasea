package dev.emilabs.brasea.operations.ingredients.application;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Modelos de leitura e consulta de ingredientes. Separados dos DTOs HTTP. */
public final class IngredientModels {

  private IngredientModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record IngredientRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  public record IngredientView(
      UUID id, UUID organizationId, UUID categoryId, String categoryName, String name, String description, String code,
      MeasurementDimension dimension, MeasurementUnit baseUnit, IngredientStatus status,
      Instant createdAt, Instant updatedAt, long version) {}

  public record CategoryView(
      UUID id, UUID organizationId, String name, String description, IngredientStatus status,
      long activeIngredientCount, Instant createdAt, Instant updatedAt, long version) {}

  public record IngredientSummary(
      long totalIngredients, long activeIngredients, long archivedIngredients, long activeCategories,
      Map<MeasurementDimension, Long> activeByDimension) {}

  public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long totalPages() {
      return totalElements == 0 ? 0 : (totalElements + size - 1) / size;
    }
  }

  public record Created<T>(T resource, boolean replayed) {}

  public enum Direction { ASC, DESC }

  public enum IngredientSort { NAME, CODE, UPDATED_AT, CREATED_AT }

  public enum CategorySort { NAME, UPDATED_AT }

  /** status nulo = todos; demais filtros nulos = sem filtro. */
  public record IngredientQuery(
      int page, int size, String search, UUID categoryId, MeasurementDimension dimension, MeasurementUnit baseUnit,
      IngredientStatus status, IngredientSort sort, Direction direction) {}

  public record CategoryQuery(
      int page, int size, String search, IngredientStatus status, CategorySort sort, Direction direction) {}

  public record AuditEntry(
      UUID organizationId, UUID actorProfileId, String entityType, UUID entityId, String action,
      List<String> changedFields, String correlationId, Instant occurredAt) {}
}
