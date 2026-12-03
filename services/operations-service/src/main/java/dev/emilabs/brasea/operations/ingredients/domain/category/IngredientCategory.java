package dev.emilabs.brasea.operations.ingredients.domain.category;

import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Categoria de ingredientes da organização. Independente das categorias de produtos do
 * catálogo. Sem hierarquia. Arquivar exige ausência de ingredientes ativos; nada é arquivado
 * ou excluído em cascata.
 */
public final class IngredientCategory {

  private final UUID id;
  private final UUID organizationId;
  private IngredientCategoryName name;
  private String description;
  private IngredientStatus status;
  private final Instant createdAt;
  private Instant updatedAt;
  private long version;

  private IngredientCategory(
      UUID id, UUID organizationId, IngredientCategoryName name, String description, IngredientStatus status,
      Instant createdAt, Instant updatedAt, long version) {
    if (id == null || organizationId == null || name == null || status == null || createdAt == null || updatedAt == null) {
      throw IngredientRuleViolation.category("A categoria está incompleta.");
    }
    if (updatedAt.isBefore(createdAt)) {
      throw IngredientRuleViolation.category("As datas da categoria são incoerentes.");
    }
    if (version < 0) {
      throw IngredientRuleViolation.category("A versão da categoria não pode ser negativa.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.name = name;
    this.description = IngredientText.description(description, IngredientRuleViolation::category);
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static IngredientCategory create(
      UUID id, UUID organizationId, IngredientCategoryName name, String description, Instant now) {
    return new IngredientCategory(id, organizationId, name, description, IngredientStatus.ACTIVE, now, now, 0);
  }

  public static IngredientCategory restore(
      UUID id, UUID organizationId, IngredientCategoryName name, String description, IngredientStatus status,
      Instant createdAt, Instant updatedAt, long version) {
    return new IngredientCategory(id, organizationId, name, description, status, createdAt, updatedAt, version);
  }

  /** Devolve os campos alterados; vazio significa nenhuma mudança, sem versão nova nem auditoria. */
  public Set<String> update(IngredientCategoryName newName, boolean descriptionPresent, String newDescription, Instant now) {
    Set<String> changed = new LinkedHashSet<>();
    if (newName != null && !newName.value().equals(name.value())) {
      name = newName;
      changed.add("name");
    }
    if (descriptionPresent) {
      String normalized = IngredientText.description(newDescription, IngredientRuleViolation::category);
      if (!Objects.equals(normalized, description)) {
        description = normalized;
        changed.add("description");
      }
    }
    touch(changed, now);
    return changed;
  }

  public Set<String> archive(long activeIngredients, Instant now) {
    if (status == IngredientStatus.ARCHIVED) {
      return Set.of();
    }
    if (activeIngredients > 0) {
      throw new IngredientRuleViolation(IngredientRuleViolation.CATEGORY_IN_USE,
          "A categoria tem ingredientes ativos. Arquive ou mova esses ingredientes antes.");
    }
    status = IngredientStatus.ARCHIVED;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  public Set<String> reactivate(Instant now) {
    if (status == IngredientStatus.ACTIVE) {
      return Set.of();
    }
    status = IngredientStatus.ACTIVE;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  public void requireAcceptsIngredients() {
    if (status != IngredientStatus.ACTIVE) {
      throw new IngredientRuleViolation(
          IngredientRuleViolation.CATEGORY_ARCHIVED, "A categoria está arquivada e não recebe ingredientes.");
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
  public IngredientCategoryName name() { return name; }
  public String description() { return description; }
  public IngredientStatus status() { return status; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }
  public long version() { return version; }
}
