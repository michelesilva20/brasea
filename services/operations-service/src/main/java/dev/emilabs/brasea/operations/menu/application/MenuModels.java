package dev.emilabs.brasea.operations.menu.application;

import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import dev.emilabs.brasea.operations.menu.domain.Availability;
import dev.emilabs.brasea.operations.menu.domain.MenuPrice;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** Modelos de leitura, escrita e consulta do cardápio. Separados dos DTOs HTTP. */
public final class MenuModels {

  private MenuModels() {}

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record MenuRequest(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  /** Item visível, com preço efetivo calculado no servidor. */
  public record MenuItemView(
      UUID id, UUID unitId, UUID productId, String productName, String productSku, UUID categoryId, String categoryName,
      Integer sectionPosition, int position, Money unitPrice, Money catalogPrice, Availability availability,
      String pauseReason, boolean hasRecipe, long version, Instant updatedAt) {

    public MenuPrice price() {
      return MenuPrice.of(unitPrice, catalogPrice);
    }
  }

  public record SectionView(UUID categoryId, String name, int position, List<MenuItemView> items) {}

  public record MenuView(UUID unitId, long version, List<SectionView> sections) {}

  public record MenuSummary(long items, long paused, long withUnitPrice, long activeProductsOffMenu, long withoutRecipe) {}

  public record Candidate(
      UUID productId, String name, String sku, UUID categoryId, String categoryName, Money catalogPrice,
      boolean hasRecipe) {}

  public record Placement(UUID unitId, UUID itemId, Money unitPrice, Money catalogPrice, Availability availability) {

    public MenuPrice price() {
      return MenuPrice.of(unitPrice, catalogPrice);
    }
  }

  /** Produto como o cardápio o enxerga. */
  public record ProductRef(UUID id, UUID categoryId, boolean archived, boolean categoryArchived) {}

  /** Item bloqueado para escrita, com o que a regra precisa saber. */
  public record LockedItem(dev.emilabs.brasea.operations.menu.domain.MenuItem item, boolean visible) {}

  /** Filtros nulos = sem filtro. */
  public record MenuQuery(String search, UUID sectionId, Availability availability) {}

  public record AuditEntry(
      UUID organizationId, UUID unitId, UUID actorProfileId, String entityType, UUID entityId, String action,
      Set<String> changedFields, String correlationId, Instant occurredAt) {}

  public record Result<T>(T value, boolean replayed) {}
}
