package dev.emilabs.brasea.operations.costing.application;

import dev.emilabs.brasea.operations.costing.application.CostModels.CostRequest;
import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado de custo (matriz 2026.12.10): costs.read para leitura (OWNER e MANAGER)
 * e costs.manage para registrar (OWNER). recipes.* e ingredients.* não servem.
 */
@Component
public class CostAccess {

  private final AuthorizedWork work;

  public CostAccess(AuthorizedWork work) {
    this.work = work;
  }

  public <T> T read(CostRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.COSTS_READ, task);
  }

  public <T> T manage(CostRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(of(request), RequestedOperation.COSTS_MANAGE, task);
  }

  private static AuthorizedWork.Request of(CostRequest request) {
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
