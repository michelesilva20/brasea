package dev.emilabs.brasea.operations.catalog.domain.category;

import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogRuleViolation;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogStatus;
import dev.emilabs.brasea.operations.catalog.domain.shared.CatalogText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Categoria de produtos comercializáveis. Pertence à organização (não à unidade).
 * Sem hierarquia. Categorias de ingredientes pertencem a outro domínio (ENG-015).
 */
public final class ProductCategory {

  private final UUID id;
  private final UUID organizationId;
  private CategoryName name;
  private String description;
  private CatalogStatus status;
  private final Instant createdAt;
  private Instant updatedAt;
  private long version;

  private ProductCategory(
      UUID id, UUID organizationId, CategoryName name, String description, CatalogStatus status,
      Instant createdAt, Instant updatedAt, long version) {
    if (id == null || organizationId == null || name == null || status == null || createdAt == null || updatedAt == null) {
      throw CatalogRuleViolation.category("A categoria está incompleta.");
    }
    if (updatedAt.isBefore(createdAt)) {
      throw CatalogRuleViolation.category("As datas da categoria são incoerentes.");
    }
    if (version < 0) {
      throw CatalogRuleViolation.category("A versão da categoria não pode ser negativa.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.name = name;
    this.description = CatalogText.description(description, CatalogRuleViolation::category);
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static ProductCategory create(UUID id, UUID organizationId, CategoryName name, String description, Instant now) {
    return new ProductCategory(id, organizationId, name, description, CatalogStatus.ACTIVE, now, now, 0);
  }

  public static ProductCategory restore(
      UUID id, UUID organizationId, CategoryName name, String description, CatalogStatus status,
      Instant createdAt, Instant updatedAt, long version) {
    return new ProductCategory(id, organizationId, name, description, status, createdAt, updatedAt, version);
  }

  /**
   * Aplica somente o que muda. Devolve os campos alterados; vazio significa nenhuma mudança,
   * sem incremento de versão e sem auditoria.
   */
  public Set<String> update(CategoryName newName, boolean descriptionPresent, String newDescription, Instant now) {
    Set<String> changed = new LinkedHashSet<>();
    if (newName != null && !newName.value().equals(name.value())) {
      name = newName;
      changed.add("name");
    }
    if (descriptionPresent) {
      String normalized = CatalogText.description(newDescription, CatalogRuleViolation::category);
      if (!Objects.equals(normalized, description)) {
        description = normalized;
        changed.add("description");
      }
    }
    touch(changed, now);
    return changed;
  }

  /** Arquivar exige ausência de produtos ativos. Não arquiva produtos em cascata. */
  public Set<String> archive(long activeProducts, Instant now) {
    if (status == CatalogStatus.ARCHIVED) {
      return Set.of();
    }
    if (activeProducts > 0) {
      throw new CatalogRuleViolation(
          CatalogRuleViolation.CATEGORY_IN_USE, "A categoria tem produtos ativos. Arquive ou mova esses produtos antes.");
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

  public void requireAcceptsProducts() {
    if (status != CatalogStatus.ACTIVE) {
      throw new CatalogRuleViolation(CatalogRuleViolation.CATEGORY_ARCHIVED, "A categoria está arquivada e não recebe produtos.");
    }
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
  public CategoryName name() { return name; }
  public String description() { return description; }
  public CatalogStatus status() { return status; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }
  public long version() { return version; }
}
