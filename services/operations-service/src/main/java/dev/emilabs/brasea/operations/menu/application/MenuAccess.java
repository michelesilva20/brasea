package dev.emilabs.brasea.operations.menu.application;

import dev.emilabs.brasea.operations.foundation.application.AuthorizedWork;
import dev.emilabs.brasea.operations.foundation.application.RequestFingerprint;
import dev.emilabs.brasea.operations.foundation.domain.AuthorizedTenant;
import dev.emilabs.brasea.operations.foundation.domain.RequestedOperation;
import dev.emilabs.brasea.operations.menu.application.MenuModels.AuditEntry;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuRequest;
import java.time.Clock;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/**
 * Contexto autorizado do cardápio (matriz 2026.12.11): menu.read para leitura, menu.manage para
 * incluir, remover, preço da unidade e ordem (OWNER) e menu.availability para pausar e reativar
 * (OWNER e MANAGER). catalog.*, recipes.* e costs.* não servem. O cardápio pertence à unidade:
 * toda operação exige a unidade, exceto a presença do produto nas unidades, que sem unidade só
 * é autorizada para quem tem escopo de organização. A ordem Identity sem cache → conferência →
 * transação → GUCs → trabalho é a do mecanismo transversal {@link AuthorizedWork}.
 */
@Component
public class MenuAccess {

  private static final Pattern IDEMPOTENCY_KEY = Pattern.compile("[A-Za-z0-9_-]{16,80}");

  private final AuthorizedWork work;
  private final Clock clock;

  public MenuAccess(AuthorizedWork work, Clock clock) {
    this.work = work;
    this.clock = clock;
  }

  public <T> T read(MenuRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(unit(request), RequestedOperation.MENU_READ, task);
  }

  /** Leitura que admite a organização inteira (unidade nula); o Identity decide o escopo. */
  public <T> T readAcrossUnits(MenuRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(of(request), RequestedOperation.MENU_READ, task);
  }

  /** Leitura feita por quem monta o cardápio (candidatos à inclusão). */
  public <T> T readForManagement(MenuRequest request, Function<AuthorizedTenant, T> task) {
    return work.read(unit(request), RequestedOperation.MENU_MANAGE, task);
  }

  public <T> T manage(MenuRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(unit(request), RequestedOperation.MENU_MANAGE, task);
  }

  public <T> T availability(MenuRequest request, Function<AuthorizedTenant, T> task) {
    return work.write(unit(request), RequestedOperation.MENU_AVAILABILITY, task);
  }

  /** Instante com precisão do PostgreSQL (microssegundos). */
  public Instant now() {
    return clock.instant().truncatedTo(ChronoUnit.MICROS);
  }

  public static String requireIdempotencyKey(String key) {
    if (key == null || !IDEMPOTENCY_KEY.matcher(key).matches()) {
      throw MenuFailure.idempotencyKeyRequired();
    }
    return key;
  }

  public static String fingerprint(String operation, String... fields) {
    return RequestFingerprint.of(operation, fields);
  }

  public static AuditEntry audit(
      AuthorizedTenant tenant, String entityType, UUID entityId, String action, Set<String> fields, Instant now) {
    return new AuditEntry(tenant.organizationId(), tenant.unitId(), tenant.profileId(), entityType, entityId, action,
        fields, tenant.correlationId(), now);
  }

  private static AuthorizedWork.Request unit(MenuRequest request) {
    if (request.unitId() == null) {
      throw MenuFailure.unitRequired();
    }
    return of(request);
  }

  private static AuthorizedWork.Request of(MenuRequest request) {
    return new AuthorizedWork.Request(
        request.accessToken(), request.organizationId(), request.unitId(), request.correlationId());
  }
}
