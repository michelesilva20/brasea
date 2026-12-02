package dev.emilabs.brasea.operations.catalog.application;

import dev.emilabs.brasea.operations.catalog.application.CatalogModels.CatalogRequest;
import dev.emilabs.brasea.operations.foundation.application.BusinessAuthorizationPort;
import dev.emilabs.brasea.operations.foundation.application.TenantContextPort;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Estabelece o contexto autorizado de cada operação do catálogo, nesta ordem:
 * 1) decisão vigente do Identity (sem cache), fora da transação, para não segurar conexão;
 * 2) conferência da organização, unidade e permissão devolvidas;
 * 3) transação local; 4) GUCs transaction-local; 5) trabalho; 6) commit ou rollback.
 * Nenhuma consulta tenant-scoped roda antes do passo 4.
 */
@Component
public class CatalogAccess {

  private final BusinessAuthorizationPort authorization;
  private final TenantContextPort tenants;
  private final TransactionTemplate writes;
  private final TransactionTemplate reads;
  private final Clock clock;

  public CatalogAccess(
      BusinessAuthorizationPort authorization, TenantContextPort tenants, PlatformTransactionManager transactions, Clock clock) {
    this.authorization = authorization;
    this.tenants = tenants;
    this.writes = new TransactionTemplate(transactions);
    this.reads = new TransactionTemplate(transactions);
    this.reads.setReadOnly(true);
    this.clock = clock;
  }

  public <T> T read(CatalogRequest request, Function<AuthorizedTenant, T> work) {
    return run(request, RequestedOperation.CATALOG_READ, reads, work);
  }

  public <T> T manage(CatalogRequest request, Function<AuthorizedTenant, T> work) {
    return run(request, RequestedOperation.CATALOG_MANAGE, writes, work);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  private <T> T run(CatalogRequest request, String permission, TransactionTemplate tx, Function<AuthorizedTenant, T> work) {
    RequestedOperation operation = new RequestedOperation(request.organizationId(), request.unitId(), permission);
    AuthorizedTenant decision = authorization.authorize(request.accessToken(), operation, request.correlationId());
    if (decision == null
        || !operation.organizationId().equals(decision.organizationId())
        || !permission.equals(decision.permission())) {
      throw AuthorizationFailure.denied();
    }
    if (operation.unitId() != null && !operation.unitId().equals(decision.unitId())) {
      throw AuthorizationFailure.unit();
    }
    AuthorizedTenant tenant = new AuthorizedTenant(
        decision.profileId(), decision.organizationId(), decision.unitId(), decision.permission(), request.correlationId());
    return tx.execute(status -> {
      tenants.bind(tenant);
      return work.apply(tenant);
    });
  }
}
