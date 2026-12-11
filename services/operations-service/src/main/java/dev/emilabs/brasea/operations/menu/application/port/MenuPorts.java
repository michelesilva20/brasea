package dev.emilabs.brasea.operations.menu.application.port;

import dev.emilabs.brasea.operations.menu.application.MenuModels.AuditEntry;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Candidate;
import dev.emilabs.brasea.operations.menu.application.MenuModels.LockedItem;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuItemView;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuQuery;
import dev.emilabs.brasea.operations.menu.application.MenuModels.MenuSummary;
import dev.emilabs.brasea.operations.menu.application.MenuModels.Placement;
import dev.emilabs.brasea.operations.menu.application.MenuModels.ProductRef;
import dev.emilabs.brasea.operations.menu.domain.MenuItem;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/**
 * Portas de saída do cardápio. Executam dentro da transação aberta pelo caso de uso, com o
 * contexto autorizado já estabelecido. As consultas filtram organização e unidade
 * explicitamente e o RLS repete o filtro no banco. Produto, categoria e ficha técnica são só
 * lidos (SELECT), no mesmo banco e transação; o cardápio nunca grava no catálogo.
 */
public final class MenuPorts {

  private MenuPorts() {}

  public interface MenuStore {

    /** Versão da estrutura; 0 quando a unidade ainda não tem cardápio. */
    long version(UUID organizationId, UUID unitId);

    /** Cria o cardápio vazio se preciso e bloqueia a linha até o fim da transação. Devolve a versão. */
    long lockMenu(UUID organizationId, UUID unitId, Instant now);

    void bumpMenu(UUID organizationId, UUID unitId, long version, Instant now);

    /** Itens visíveis (produto e categoria ativos, não removidos), na ordem do cardápio. */
    List<MenuItemView> items(UUID organizationId, UUID unitId, MenuQuery query);

    Optional<MenuItemView> item(UUID organizationId, UUID unitId, UUID itemId);

    /** Itens visíveis dos produtos pedidos. */
    List<MenuItemView> itemsOfProducts(UUID organizationId, UUID unitId, Collection<UUID> productIds);

    Map<UUID, ProductRef> products(UUID organizationId, Collection<UUID> productIds);

    /** Produtos pedidos que já têm item não removido na unidade. */
    Set<UUID> productsOnMenu(UUID organizationId, UUID unitId, Collection<UUID> productIds);

    /** Garante a seção da categoria (no fim, quando nova). */
    void ensureSection(UUID organizationId, UUID unitId, UUID categoryId, Instant now);

    /** Próxima posição livre na seção (itens não removidos da categoria). */
    int nextPosition(UUID organizationId, UUID unitId, UUID categoryId);

    void insert(UUID organizationId, UUID unitId, MenuItem item, int position, Instant now);

    /** Bloqueia o item (SELECT … FOR UPDATE). Vazio quando não existe na unidade. */
    Optional<LockedItem> lock(UUID organizationId, UUID unitId, UUID itemId);

    void update(UUID organizationId, UUID unitId, MenuItem item, Instant now);

    void remove(UUID organizationId, UUID unitId, UUID itemId, long version, Instant now);

    void reorder(
        UUID organizationId, UUID unitId, Map<UUID, Integer> sections, Map<UUID, Integer> items, Instant now);

    MenuSummary summary(UUID organizationId, UUID unitId);

    List<Candidate> candidates(UUID organizationId, UUID unitId, String search, int limit);

    /** unitId nulo = todas as unidades visíveis no contexto (o RLS repete o escopo). */
    List<Placement> placements(UUID organizationId, UUID unitId, UUID productId);
  }

  public interface MenuAuditLog {
    void record(AuditEntry entry);
  }

  public interface MenuIdempotency {

    sealed interface Claim permits Claimed, Replay, Mismatch {}

    record Claimed() implements Claim {}

    record Replay(UUID resourceId) implements Claim {}

    record Mismatch() implements Claim {}

    Claim claim(UUID organizationId, UUID actorProfileId, String operation, String key, String requestHash, Instant now);

    void complete(UUID organizationId, UUID actorProfileId, String operation, String key, UUID resourceId, int status);
  }
}
