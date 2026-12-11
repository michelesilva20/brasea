package dev.emilabs.brasea.operations.recipes.application;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.recipes.domain.RecipeStatus;
import dev.emilabs.brasea.operations.recipes.domain.RecipeYield;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Modelos de leitura e consulta de fichas técnicas. Separados dos DTOs HTTP. */
public final class RecipeModels {

  private RecipeModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record RecipeRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  /** Produto do catálogo como Recipes o enxerga. */
  public record ProductRef(UUID id, boolean archived) {}

  public record ItemView(
      UUID ingredientId, String ingredientName, boolean ingredientArchived, MeasurementDimension dimension,
      BigDecimal quantity, MeasurementUnit unit, BigDecimal canonicalQuantity) {}

  public record ContentView(RecipeYield yield, List<ItemView> items, List<String> steps, String notes) {}

  public record RecipeView(
      UUID id, UUID organizationId, String name, String description, UUID productId, String productName,
      String productStatus, RecipeStatus status, Integer currentVersion, Instant publishedAt, boolean unpublishedChanges,
      ContentView draft, Instant createdAt, Instant updatedAt, long version) {}

  public record RecipeListView(
      UUID id, UUID organizationId, String name, String description, UUID productId, String productName,
      String productStatus, RecipeStatus status, Integer currentVersion, Instant publishedAt, boolean unpublishedChanges,
      int draftItemCount, Instant createdAt, Instant updatedAt, long version) {}

  public record VersionView(
      UUID recipeId, int number, boolean current, Instant publishedAt, UUID publishedBy, ContentView content) {}

  public record VersionListView(
      int number, boolean current, Instant publishedAt, UUID publishedBy, int itemCount, RecipeYield yield) {}

  public record RecipeSummary(
      long activeRecipes, long archivedRecipes, long publishedRecipes, long activeWithoutProduct,
      long activeProductsWithoutRecipe, long unpublishedChanges) {}

  public record Page<T>(List<T> items, int page, int size, long totalElements) {
    public long totalPages() {
      return totalElements == 0 ? 0 : (totalElements + size - 1) / size;
    }
  }

  public record Created<T>(T resource, long recipeVersion, boolean replayed) {}

  public enum Direction { ASC, DESC }

  public enum RecipeSort { NAME, UPDATED_AT, CREATED_AT }

  public enum ProductLink { LINKED, UNLINKED }

  /** status nulo = todos; demais filtros nulos = sem filtro. */
  public record RecipeQuery(
      int page, int size, String search, RecipeStatus status, ProductLink productLink, UUID productId, RecipeSort sort,
      Direction direction) {}

  public record AuditEntry(
      UUID organizationId, UUID actorProfileId, UUID recipeId, String action, List<String> changedFields,
      Integer versionNumber, String correlationId, Instant occurredAt) {}
}
