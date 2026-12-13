package dev.emilabs.brasea.operations.costing.application.usecase;

import dev.emilabs.brasea.operations.costing.application.CostAccess;
import dev.emilabs.brasea.operations.costing.application.CostFailure;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostEntry;
import dev.emilabs.brasea.operations.costing.application.CostModels.CostRequest;
import dev.emilabs.brasea.operations.costing.application.CostModels.Recorded;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.CostIdempotency;
import dev.emilabs.brasea.operations.costing.application.port.CostPorts.IngredientCostStore;
import dev.emilabs.brasea.operations.costing.domain.CostRuleViolation;
import dev.emilabs.brasea.operations.costing.domain.ReferenceCost;
import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Registra um custo novo. O livro é imutável: corrigir é registrar de novo. A chave de
 * idempotência é reivindicada na mesma transação; uma falha desfaz tudo.
 */
@Component
public class RecordIngredientCost {

  public static final String OPERATION = "RECORD_INGREDIENT_COST";
  private static final Pattern KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  public record Command(String amount, String currency, String quantity, String unit) {}

  private final CostAccess access;
  private final IngredientCostStore costs;
  private final CostIdempotency idempotency;
  private final Clock clock;

  public RecordIngredientCost(CostAccess access, IngredientCostStore costs, CostIdempotency idempotency, Clock clock) {
    this.access = access;
    this.costs = costs;
    this.idempotency = idempotency;
    this.clock = clock;
  }

  public Recorded execute(CostRequest request, UUID ingredientId, String key, Command command) {
    if (key == null || !KEY.matcher(key).matches()) {
      throw CostFailure.idempotencyKeyRequired();
    }
    return access.manage(request, tenant -> {
      var ingredient = costs.ingredient(tenant.organizationId(), ingredientId).orElseThrow(CostFailure::ingredientNotFound);
      ReferenceCost cost = ReferenceCost.parse(
          command.amount(), command.currency(), command.quantity(), command.unit(), ingredient.dimension());
      String hash = RequestFingerprint.of(OPERATION, ingredientId.toString(), cost.amount().toPlainString(),
          cost.quantity().toPlainString(), cost.unit().name());
      Instant now = clock.instant().truncatedTo(ChronoUnit.MICROS);
      var claim = idempotency.claim(tenant.organizationId(), tenant.profileId(), OPERATION, key, hash, now);
      if (claim instanceof CostIdempotency.Mismatch) {
        throw CostFailure.idempotencyConflict();
      }
      if (claim instanceof CostIdempotency.Replay replay) {
        return new Recorded(costs.entry(tenant.organizationId(), replay.ingredientId(), replay.number())
            .orElseThrow(CostFailure::idempotencyConflict), true);
      }
      // Depois da repetição: um reenvio continua respondendo mesmo se o ingrediente foi arquivado.
      if (ingredient.archived()) {
        throw CostRuleViolation.ingredientArchived();
      }
      CostEntry entry = costs.append(
          tenant.organizationId(), ingredientId, cost, now, tenant.profileId(), tenant.correlationId());
      idempotency.complete(tenant.organizationId(), tenant.profileId(), OPERATION, key, ingredientId, entry.number());
      return new Recorded(entry, false);
    });
  }
}
