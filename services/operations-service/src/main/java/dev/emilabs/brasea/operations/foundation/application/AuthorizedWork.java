package dev.emilabs.brasea.operations.foundation.application;

import dev.emilabs.brasea.operations.foundation.domain.AuthorizationFailure;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import java.util.UUID;
import java.util.function.Function;
import org.springframework.stereotype.Component;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Mecanismo transversal que estabelece o contexto autorizado de uma operação de negócio,
 * nesta ordem: 1) decisão vigente do Identity (sem cache), fora da transação, para não segurar
 * conexão; 2) conferência da organização, unidade e permissão devolvidas; 3) transação local;
 * 4) GUCs transaction-local; 5) trabalho; 6) commit ou rollback. Nenhuma consulta
 * tenant-scoped roda antes do passo 4. Usado por Catalog (ENG-014) e Ingredients (ENG-015);
 * cada módulo escolhe a própria permissão.
 */
@Component
public class AuthorizedWork {

  /** Requisição autenticada: o contexto pedido ainda não é prova de autorização. */
  public record Request(String accessToken, UUID organizationId, UUID unitId, String correlationId) {}

  private final BusinessAuthorizationPort authorization;
  private final TenantContextPort tenants;
  private final TransactionTemplate writes;
  private final TransactionTemplate reads;

  public AuthorizedWork(
      BusinessAuthorizationPort authorization, TenantContextPort tenants, PlatformTransactionManager transactions) {
    this.authorization = authorization;
    this.tenants = tenants;
    this.writes = new TransactionTemplate(transactions);
    this.reads = new TransactionTemplate(transactions);
    this.reads.setReadOnly(true);
  }

  public <T> T read(Request request, String permission, Function<AuthorizedTenant, T> work) {
    return run(request, permission, reads, work);
  }

  public <T> T write(Request request, String permission, Function<AuthorizedTenant, T> work) {
    return run(request, permission, writes, work);
  }

  private <T> T run(Request request, String permission, TransactionTemplate tx, Function<AuthorizedTenant, T> work) {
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
