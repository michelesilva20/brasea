package dev.emilabs.brasea.operations.ingredients.domain.ingredient;

import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementDimension;
import dev.emilabs.brasea.operations.ingredients.domain.measurement.MeasurementUnit;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientRuleViolation;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientStatus;
import dev.emilabs.brasea.operations.ingredients.domain.shared.IngredientText;
import java.time.Instant;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;

/**
 * Ingrediente ou insumo gastronômico da organização. Guarda identificação, categoria opcional,
 * dimensão de medida e unidade base. Não guarda saldo, custo, fornecedor nem receita
 * (Inventory, Costing e Recipes são outras missões) e não é produto comercializável.
 *
 * <p>Política restritiva de medida: a dimensão é fixada na criação e nunca muda. A unidade base
 * pode trocar somente por outra da mesma dimensão (por exemplo KG → G), o que é uma conversão
 * exata e não altera a grandeza registrada.
 */
public final class Ingredient {

  private final UUID id;
  private final UUID organizationId;
  private UUID categoryId;
  private IngredientName name;
  private String description;
  private IngredientCode code;
  private final MeasurementDimension dimension;
  private MeasurementUnit baseUnit;
  private IngredientStatus status;
  private final Instant createdAt;
  private Instant updatedAt;
  private long version;

  private Ingredient(
      UUID id, UUID organizationId, UUID categoryId, IngredientName name, String description, IngredientCode code,
      MeasurementDimension dimension, MeasurementUnit baseUnit, IngredientStatus status, Instant createdAt,
      Instant updatedAt, long version) {
    if (id == null || organizationId == null || name == null || dimension == null || baseUnit == null
        || status == null || createdAt == null || updatedAt == null) {
      throw IngredientRuleViolation.ingredient("O ingrediente está incompleto.");
    }
    if (baseUnit.dimension() != dimension) {
      throw IngredientRuleViolation.incompatibleUnit(
          "A unidade base " + baseUnit.name() + " não pertence à dimensão " + dimension.name() + ".");
    }
    if (updatedAt.isBefore(createdAt)) {
      throw IngredientRuleViolation.ingredient("As datas do ingrediente são incoerentes.");
    }
    if (version < 0) {
      throw IngredientRuleViolation.ingredient("A versão do ingrediente não pode ser negativa.");
    }
    this.id = id;
    this.organizationId = organizationId;
    this.categoryId = categoryId;
    this.name = name;
    this.description = IngredientText.description(description, IngredientRuleViolation::ingredient);
    this.code = code;
    this.dimension = dimension;
    this.baseUnit = baseUnit;
    this.status = status;
    this.createdAt = createdAt;
    this.updatedAt = updatedAt;
    this.version = version;
  }

  public static Ingredient create(
      UUID id, UUID organizationId, UUID categoryId, IngredientName name, String description, IngredientCode code,
      MeasurementDimension dimension, MeasurementUnit baseUnit, Instant now) {
    return new Ingredient(
        id, organizationId, categoryId, name, description, code, dimension, baseUnit, IngredientStatus.ACTIVE, now, now, 0);
  }

  public static Ingredient restore(
      UUID id, UUID organizationId, UUID categoryId, IngredientName name, String description, IngredientCode code,
      MeasurementDimension dimension, MeasurementUnit baseUnit, IngredientStatus status, Instant createdAt,
      Instant updatedAt, long version) {
    return new Ingredient(
        id, organizationId, categoryId, name, description, code, dimension, baseUnit, status, createdAt, updatedAt, version);
  }

  /**
   * Mudanças permitidas. Nome e unidade base nulos não mudam. Os indicadores "present" dizem se
   * o campo veio no corpo (inclusive nulo, para limpar código, categoria ou descrição).
   */
  public record Changes(
      IngredientName name,
      boolean codePresent, IngredientCode code,
      boolean categoryPresent, UUID categoryId,
      boolean descriptionPresent, String description,
      MeasurementUnit baseUnit) {}

  public Set<String> update(Changes changes, Instant now) {
    if (changes.baseUnit() != null && changes.baseUnit().dimension() != dimension) {
      throw new IngredientRuleViolation(IngredientRuleViolation.DIMENSION_IMMUTABLE,
          "A dimensão de medida não pode mudar depois da criação. " + changes.baseUnit().name()
              + " não pertence a " + dimension.name() + ".");
    }
    Set<String> changed = new LinkedHashSet<>();
    if (changes.name() != null && !changes.name().value().equals(name.value())) {
      name = changes.name();
      changed.add("name");
    }
    if (changes.codePresent() && !Objects.equals(changes.code(), code)) {
      code = changes.code();
      changed.add("code");
    }
    if (changes.categoryPresent() && !Objects.equals(changes.categoryId(), categoryId)) {
      categoryId = changes.categoryId();
      changed.add("categoryId");
    }
    if (changes.descriptionPresent()) {
      String normalized = IngredientText.description(changes.description(), IngredientRuleViolation::ingredient);
      if (!Objects.equals(normalized, description)) {
        description = normalized;
        changed.add("description");
      }
    }
    if (changes.baseUnit() != null && changes.baseUnit() != baseUnit) {
      baseUnit = changes.baseUnit();
      changed.add("baseUnit");
    }
    touch(changed, now);
    return changed;
  }

  public Set<String> archive(Instant now) {
    if (status == IngredientStatus.ARCHIVED) {
      return Set.of();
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
  public IngredientName name() { return name; }
  public String description() { return description; }
  public IngredientCode code() { return code; }
  public MeasurementDimension dimension() { return dimension; }
  public MeasurementUnit baseUnit() { return baseUnit; }
  public IngredientStatus status() { return status; }
  public Instant createdAt() { return createdAt; }
  public Instant updatedAt() { return updatedAt; }
  public long version() { return version; }
}
