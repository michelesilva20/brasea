package dev.emilabs.brasea.operations.ingredients.application;

import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import dev.emilabs.brasea.operations.ingredients.application.IngredientModels.IngredientRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado das operações de ingredientes: ingredients.read para leitura e
 * ingredients.manage para escrita (matriz 2026.12.03). catalog.* e inventory.* não servem.
 * A ordem Identity sem cache → conferência → transação → GUCs → trabalho é a do mecanismo
 * transversal {@link AuthorizedWork}.
 */
@Component
public class IngredientAccess {

  private final AuthorizedWork work;
  private final Clock clock;

  public IngredientAccess(AuthorizedWork work, Clock clock) {
    this.work = work;
    this.clock = clock;
  }

  public <T> T read(IngredientRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.INGREDIENTS_READ, task);
  }

  public <T> T manage(IngredientRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(of(request), RequestedOperation.INGREDIENTS_MANAGE, task);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static AuthorizedWork.Request of(IngredientRequest request) {
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
