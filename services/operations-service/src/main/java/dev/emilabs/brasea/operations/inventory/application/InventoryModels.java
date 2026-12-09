package dev.emilabs.brasea.operations.inventory.application;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.inventory.domain.MovementType;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Modelos de leitura, escrita e consulta de estoque. Separados dos DTOs HTTP. */
public final class InventoryModels {

  private InventoryModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record InventoryRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  /** O que uma movimentação precisa saber do ingrediente. A dimensão é imutável. */
  public record StockItem(UUID id, String name, MeasurementDimension dimension, MeasurementUnit baseUnit, boolean archived) {}

  public record BalanceView(
      UUID ingredientId, UUID unitId, String ingredientName, String ingredientCode, UUID categoryId, String categoryName,
      boolean archived, MeasurementDimension dimension, MeasurementUnit baseUnit, BigDecimal onHand, BigDecimal reserved,
      Instant lastMovementAt) {

    public BigDecimal available() {
      return onHand.subtract(reserved);
    }
  }

  public record MovementView(
      UUID id, UUID organizationId, UUID unitId, UUID ingredientId, String ingredientName, MeasurementDimension dimension,
      MovementType type, BigDecimal quantity, MeasurementUnit unit, BigDecimal delta, BigDecimal balanceAfter, String reason,
      UUID reversesMovementId, UUID reversedByMovementId, UUID actorProfileId, Instant createdAt) {}

  /** Linha nova do livro. Imutável depois de gravada. */
  public record NewMovement(
      UUID id, UUID organizationId, UUID unitId, UUID ingredientId, MovementType type, BigDecimal quantity,
      MeasurementUnit unit, BigDecimal delta, BigDecimal balanceAfter, String reason, UUID reversesMovementId,
      UUID actorProfileId, String correlationId, Instant createdAt) {}

  /** O que o estorno precisa da movimentação original. */
  public record MovementRecord(UUID id, UUID ingredientId, MovementType type, BigDecimal delta) {}

  public record InventorySummary(
      long activeIngredients, long inStock, long outOfStock, long movementsLast7Days, long lossesLast7Days) {}

  public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long totalPages() {
      return totalElements == 0 ? 0 : (totalElements + size - 1) / size;
    }
  }

  public record Created<T>(T resource, boolean replayed) {}

  public enum Direction { ASC, DESC }

  public enum BalanceSort { NAME, ON_HAND, LAST_MOVEMENT_AT }

  public enum StockFilter { IN_STOCK, OUT_OF_STOCK, ALL }

  /** archived nulo = todos os ingredientes. */
  public record BalanceQuery(
      int page, int size, String search, UUID categoryId, MeasurementDimension dimension, Boolean archived,
      StockFilter stock, BalanceSort sort, Direction direction) {}

  /** Filtros nulos = sem filtro. from inclusivo, to exclusivo. */
  public record MovementQuery(int page, int size, UUID ingredientId, MovementType type, Instant from, Instant to) {}
}
