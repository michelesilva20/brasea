package dev.emilabs.brasea.operations.catalog.domain.product;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;
import dev.emilabs.brasea.operations.catalog.domain.shared.Money;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Produto comercializável do catálogo da organização. Guarda identificação comercial,
 * categoria, preço base de catálogo e status. Não guarda custo, margem, estoque, receita
 * nem preço final de cardápio.
 */
public final class Product {

  private final UUID id;
  private final UUID organizationId;
  private UUID categoryId;
  private ProductName name;
  private String description;
  private ProductSku sku;
  private Money basePrice;
  private CatalogStatus status;
  private final Instant createdAt;
  private Instant updatedAt;
  private long version;

  private Product(
      UUID id, UUID organizationId, UUID categoryId, ProductName name, String description, ProductSku sku,
      Money basePrice, CatalogStatus status, Instant createdAt, Instant updatedAt, long version) {
    if (id == null || organizationId == null || categoryId == null || name == null || sku == null
        || basePrice == null || status == null || createdAt == null || updatedAt == null) {
      throw CatalogRuleViolation.product("O produto está incompleto.");
    }
    if (updatedAt.isBefore(createdAt)) {
      throw CatalogRuleViolation.product("As datas do produto são incoerentes.");
    }
    if (version < 0) {
      throw CatalogRuleViolation.product("A versão do produto não pode ser negativa.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.categoryId = categoryId;
    this.name = name;
    this.description = CatalogText.description(description, CatalogRuleViolation::product);
    this.sku = sku;
    this.basePrice = basePrice;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static Product create(
      UUID id, UUID organizationId, UUID categoryId, ProductName name, String description, ProductSku sku,
      Money basePrice, Instant now) {
    return new Product(id, organizationId, categoryId, name, description, sku, basePrice, CatalogStatus.ACTIVE, now, now, 0);
  }

  public static Product restore(
      UUID id, UUID organizationId, UUID categoryId, ProductName name, String description, ProductSku sku,
      Money basePrice, CatalogStatus status, Instant createdAt, Instant updatedAt, long version) {
    return new Product(id, organizationId, categoryId, name, description, sku, basePrice, status, createdAt, updatedAt, version);
  }

  /** Mudanças permitidas. Campos nulos (exceto descrição presente) não mudam. */
  public record Changes(
      ProductName name, ProductSku sku, UUID categoryId, boolean descriptionPresent, String description, Money basePrice) {}

  public Set<String> update(Changes changes, Instant now) {
    Set<String> changed = new LinkedHashSet<>();
    if (changes.name() != null && !changes.name().value().equals(name.value())) {
      name = changes.name();
      changed.add("name");
    }
    if (changes.sku() != null && !changes.sku().value().equals(sku.value())) {
      sku = changes.sku();
      changed.add("sku");
    }
    if (changes.categoryId() != null && !changes.categoryId().equals(categoryId)) {
      categoryId = changes.categoryId();
      changed.add("categoryId");
    }
    if (changes.descriptionPresent()) {
      String normalized = CatalogText.description(changes.description(), CatalogRuleViolation::product);
      if (!Objects.equals(normalized, description)) {
        description = normalized;
        changed.add("description");
      }
    }
    if (changes.basePrice() != null && !changes.basePrice().sameAs(basePrice)) {
      basePrice = changes.basePrice();
      changed.add("basePrice");
    }
    touch(changed, now);
    return changed;
  }

  public Set<String> archive(Instant now) {
    if (status == CatalogStatus.ARCHIVED) {
      return Set.of();
    }
    status = CatalogStatus.ARCHIVED;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  public Set<String> reactivate(Instant now) {
    if (status == CatalogStatus.ACTIVE) {
      return Set.of();
    }
    status = CatalogStatus.ACTIVE;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  private void touch(Set<String> changed, Instant now) {
    if (changed.isEmpty()) {
      return;
    }
    updatedAt = now.isBefore(createdAt) ? createdAt : now;
    version = version + 1;
  }

  public UUID id() { return id; }
  public UUID organizationId() { return organizationId; }
  public UUID categoryId() { return categoryId; }
  public ProductName name() { return name; }
  public String description() { return description; }
  public ProductSku sku() { return sku; }
  public Money basePrice() { return basePrice; }
  public CatalogStatus status() { return status; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }
  public long version() { return version; }
}
