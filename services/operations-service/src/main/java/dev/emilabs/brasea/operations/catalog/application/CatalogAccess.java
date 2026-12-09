package dev.emilabs.brasea.operations.catalog.application;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado das operações do catálogo: catalog.read para leitura e catalog.manage
 * para escrita. A ordem (Identity sem cache → conferência → transação → GUCs → trabalho) é
 * garantida pelo mecanismo transversal {@link AuthorizedWork} da fundação.
 */
@Component
public class CatalogAccess {

  private final AuthorizedWork work;
  private final Clock clock;

  public CatalogAccess(AuthorizedWork work, Clock clock) {
    this.work = work;
    this.clock = clock;
  }

  public <T> T read(CatalogRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.CATALOG_READ, task);
  }

  public <T> T manage(CatalogRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(of(request), RequestedOperation.CATALOG_MANAGE, task);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private static AuthorizedWork.Request of(CatalogRequest request) {
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
