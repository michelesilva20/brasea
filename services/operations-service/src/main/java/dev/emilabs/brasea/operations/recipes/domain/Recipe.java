package dev.emilabs.brasea.operations.recipes.domain;

import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Ficha técnica da organização (P1). Guarda o cabeçalho, o produto opcional (P2), o número da
 * versão publicada corrente e se o rascunho mudou desde a última publicação (P3). O conteúdo
 * do rascunho e das versões é {@link RecipeContent}; versões publicadas nunca mudam. Sem custo,
 * preço, fator de perda (P5) nem sub-receita (P6).
 */
public final class Recipe {

  private final UUID id;
  private final UUID organizationId;
  private String name;
  private String description;
  private UUID productId;
  private RecipeStatus status;
  private Integer currentVersion;
  private Instant publishedAt;
  private boolean draftDirty;
  private final Instant createdAt;
  private Instant updatedAt;
  private long version;

  private Recipe(
      UUID id, UUID organizationId, String name, String description, UUID productId, RecipeStatus status,
      Integer currentVersion, Instant publishedAt, boolean draftDirty, Instant createdAt, Instant updatedAt, long version) {
    if (id == null || organizationId == null || status == null || createdAt == null || updatedAt == null) {
      throw RecipeRuleViolation.validation("A ficha técnica está incompleta.");
    }
    if ((currentVersion == null) != (publishedAt == null) || (currentVersion != null && currentVersion < 1)) {
      throw RecipeRuleViolation.validation("A versão publicada da ficha é incoerente.");
    }
    if (updatedAt.isBefore(createdAt) || version < 0) {
      throw RecipeRuleViolation.validation("As datas ou a versão da ficha são incoerentes.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.name = RecipeText.name(name);
    this.description = RecipeText.description(description);
    this.productId = productId;
    this.status = status;
    this.currentVersion = currentVersion;
    this.publishedAt = publishedAt;
    this.draftDirty = draftDirty;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static Recipe create(UUID id, UUID organizationId, String name, String description, UUID productId, Instant now) {
    return new Recipe(id, organizationId, name, description, productId, RecipeStatus.ACTIVE, null, null, false, now, now, 0);
  }

  public static Recipe restore(
      UUID id, UUID organizationId, String name, String description, UUID productId, RecipeStatus status,
      Integer currentVersion, Instant publishedAt, boolean draftDirty, Instant createdAt, Instant updatedAt, long version) {
    return new Recipe(id, organizationId, name, description, productId, status, currentVersion, publishedAt, draftDirty,
        createdAt, updatedAt, version);
  }

  /** Nome nulo não muda. Os indicadores "present" dizem se o campo veio (nulo limpa). */
  public record Changes(String name, boolean descriptionPresent, String description, boolean productPresent, UUID productId) {}

  public Set<String> update(Changes changes, Instant now) {
    requireActive();
    Set<String> changed = new LinkedHashSet<>();
    if (changes.name() != null) {
      String normalized = RecipeText.name(changes.name());
      if (!normalized.equals(name)) {
        name = normalized;
        changed.add("name");
      }
    }
    if (changes.descriptionPresent()) {
      String normalized = RecipeText.description(changes.description());
      if (!Objects.equals(normalized, description)) {
        description = normalized;
        changed.add("description");
      }
    }
    if (changes.productPresent() && !Objects.equals(changes.productId(), productId)) {
      productId = changes.productId();
      changed.add("productId");
    }
    touch(changed, now);
    return changed;
  }

  /** Rascunho substituído. Sem mudança efetiva, nada muda. */
  public Set<String> draftSaved(boolean contentChanged, Instant now) {
    requireActive();
    if (!contentChanged) {
      return Set.of();
    }
    draftDirty = true;
    Set<String> changed = Set.of("draft");
    touch(changed, now);
    return changed;
  }

  /**
   * Publica o rascunho como a próxima versão e a torna corrente. Exige ficha ativa, rendimento
   * e ao menos um item, e mudança desde a última publicação. Devolve o número publicado.
   */
  public int publish(RecipeContent draft, Instant now) {
    requireActive();
    if (draft == null || !draft.publishable()) {
      throw RecipeRuleViolation.recipeEmpty();
    }
    if (currentVersion != null && !draftDirty) {
      throw RecipeRuleViolation.recipeUnchanged();
    }
    currentVersion = currentVersion == null ? 1 : currentVersion + 1;
    publishedAt = now.isBefore(createdAt) ? createdAt : now;
    draftDirty = false;
    touch(Set.of("currentVersion"), now);
    return currentVersion;
  }

  public Set<String> archive(Instant now) {
    if (status == RecipeStatus.ARCHIVED) {
      return Set.of();
    }
    status = RecipeStatus.ARCHIVED;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  public Set<String> restoreActive(Instant now) {
    if (status == RecipeStatus.ACTIVE) {
      return Set.of();
    }
    status = RecipeStatus.ACTIVE;
    Set<String> changed = Set.of("status");
    touch(changed, now);
    return changed;
  }

  public void requireActive() {
    if (status != RecipeStatus.ACTIVE) {
      throw RecipeRuleViolation.recipeArchived();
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
  public String name() { return name; }
  public String nameKey() { return RecipeText.key(name); }
  public String description() { return description; }
  public UUID productId() { return productId; }
  public RecipeStatus status() { return status; }
  public Integer currentVersion() { return currentVersion; }
  public Instant publishedAt() { return publishedAt; }
  public boolean draftDirty() { return draftDirty; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }
  public long version() { return version; }
}
