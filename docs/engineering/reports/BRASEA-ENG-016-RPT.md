# BRASEA-ENG-016 — Inventory Management — Relatório de execução

Data: 08–09/12/2026. Modo: EXECUTION. Workspace: `C:\projetos\brasea`.

## 1. Identificação

- Branch: `feat/eng-016-inventory-management`, criada a partir de `7509b03`.
- Commits: 8, de `948db22` a `89bb9d4` (lista na seção 11). O commit de documentação que registra este relatório vem em seguida.
- Sem push, merge ou deploy.

## 2. Escopo entregue

Decisões da seção 18 da missão, aprovadas pela proprietária em 08/12/2026 ("ok com as propostas, 4- simm"):

1. Saldo por organização + unidade + ingrediente.
2. Tipos RECEIPT, ADJUSTMENT_IN, ADJUSTMENT_OUT, LOSS, COUNT e REVERSAL. O consumo por pedido fica para a ENG-020.
3. Reserva só preparada: `reserved` existe e é sempre 0.
4. O MANAGER registra contagem e perda pela nova permissão `inventory.count` (OWNER + MANAGER), sem ampliar `inventory.manage`.
5. Sem lotes nem validade.
6. Sem estoque mínimo.
7. Ingrediente arquivado recusa entrada com 409 `INGREDIENT_ARCHIVED` e aceita saída, perda, contagem e estorno.
8. A dimensão COUNT (UNIT) aceita só inteiros.
9. Sem transferências e sem datas retroativas.

Fora do escopo, como pedido: custo, receitas, fornecedores, Kafka/Outbox, novo microsserviço, dados fictícios de estoque, custo ou margem.

## 3. Contrato e Identity

- `contracts/openapi/inventory.v1.yaml` (novo). Rotas sob `/api/v1/operations/organizations/{organizationId}/inventory`:
  - `GET /balances`, `GET /balances/{ingredientId}`, `GET /summary`, `GET /movements`;
  - `POST /movements` (Idempotency-Key), `POST /movements/{movementId}/reverse` (Idempotency-Key, motivo de 3 a 280 caracteres).
- `unitId` é obrigatório em todas as rotas, inclusive para o OWNER.
- Quantidades só como texto decimal: entrada `\d{1,12}(\.\d{1,6})?`; saldo canônico com até 15 dígitos inteiros e 6 casas.
- `pnpm openapi:lint` inclui o novo contrato.
- Identity: `inventory.count` acrescentada à matriz técnica, que passa a `2026.12.08`. OWNER e MANAGER recebem a permissão; `inventory.manage` continua só com o OWNER. Teste de domínio novo prova que o MANAGER conta sem ganhar `inventory.manage`.

## 4. Backend (operations-service)

- Módulo Spring Modulith `inventory` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}). Reutiliza a medição de `ingredients` pela interface nomeada `measurement`; ArchUnit e Modulith verificam os limites.
- `V4__inventory.sql`:
  - `stock_balances` com PK (organização, unidade, ingrediente), FK composta para o ingrediente da mesma organização e `on_hand >= 0`;
  - `stock_movements` imutável (grants só SELECT e INSERT), com tipo, sinal, motivo e estorno checados no banco, e estorno único por movimentação;
  - `inventory_idempotency` durável;
  - RLS FORCE por organização **e** unidade. A inserção exige o ator da GUC e a permissão certa para o tipo (`inventory.manage` para entrada, ajustes e estorno; `inventory.count` para perda e contagem).
- Casos de uso:
  - `RecordStockMovement`: bloqueia o saldo (`insert … on conflict do nothing` + `select … for update`), aplica a regra, grava movimento e saldo e conclui a idempotência na mesma transação;
  - `ReverseStockMovement`: efeito oposto, uma única vez;
  - `QueryInventory`.
- Contagem: o cliente informa o total contado; o servidor grava a diferença sob bloqueio.
- Conversão exata para a unidade canônica (G, ML, UNIT). Nunca arredonda: mais de 6 casas depois da conversão dá 400 `INVALID_QUANTITY`. Nenhum `float` ou `double` no módulo (regra ArchUnit).
- Erros do banco traduzidos: saldo negativo → 409 `INSUFFICIENT_STOCK`; estorno duplicado → 409 `MOVEMENT_ALREADY_REVERSED`; estouro numérico → 400 `INVALID_QUANTITY`.

## 5. Gateway

- `OperationsInventoryRoute`: rotas explícitas `operations-inventory-read` (GETs) e `operations-inventory-movements` (POSTs), com TokenRelay. Nenhum curinga amplo.
- `GatewayFoundationTest` prova CSRF nos dois POSTs.

## 6. Frontend

- `/app/management/inventory`:
  - saldos da unidade na unidade base do ingrediente e na canônica;
  - cinco indicadores do `/summary`;
  - filtros (busca, categoria, dimensão, saldo, status do ingrediente, ordenação) e paginação.
- `/app/management/inventory/movements`: histórico com filtros (ingrediente, tipo e período) e estorno com motivo, visível só com `inventory.manage` e só para movimentações ainda não estornadas.
- Formulário de movimentação (React Hook Form + Zod):
  - os tipos seguem a permissão: OWNER entrada, ajustes, perda e contagem; MANAGER só perda e contagem;
  - quantidade em texto decimal, nunca convertida em número; unidades da dimensão do ingrediente; COUNT só inteiro;
  - motivo obrigatório em ajustes e perda; ingrediente arquivado não recebe entrada;
  - Idempotency-Key reaproveitada só para o mesmo conteúdo.
- `useInventoryScope` envia `unitId` em toda chamada. O OWNER usa a unidade selecionada; papéis de unidade usam uma unidade atribuída. Sem unidade, a tela pede a seleção e não chama a API.
- Navegação de Management, índice (cai em estoque quando é o único destino), rotas com `AccessGate inventory.read`, busca do workspace e ícones.
- Sem dependência nova.

## 7. Testes automatizados

| Suíte | Resultado | Destaques |
|---|---|---|
| `InventoryIT` (Testcontainers `postgres:18.7`) | 16/16 | migrations e grants; ciclo das movimentações; idempotência; concorrência; RLS por unidade e organização; papéis; Identity indisponível |
| `InventoryDomainTest` | 11/11 | conversão exata, recusa de arredondamento, inteiros em UNIT, efeitos e estorno |
| `OperationsArchitectureTest` | 20/20 | módulos {foundation, catalog, ingredients, inventory}; sem float em `..inventory..` |
| `OperationsInventoryRouteTest` | 2/2 | rotas explícitas |
| `MembershipDomainTest` (identity) | 5/5 | matriz `2026.12.08` |
| `inventory.test.tsx` | 8/8 | saldos com `unitId`, registro com Idempotency-Key, validações, conflito, MANAGER, estorno, CASHIER, revogação |
| `decimal.test.ts` | 4/4 | validação e formatação sem número binário |
| `catalog.test.ts` | +1 | Management abre em estoque quando só `inventory.read` autoriza |

## 8. E2E real e evidências visuais

**NOT APPLICABLE**, por decisão da proprietária em 09/12/2026: "nao precisa fazer o E2E, eu vou testar tudo depois".

- Não houve ensaio ao vivo nem capturas em `docs/engineering/evidence/BRASEA-ENG-016/`.
- A suíte Playwright padrão também não foi executada nesta missão.
- Nenhum serviço, Vite ou configuração temporária do Keycloak foi iniciado ou alterado para o E2E; nada precisou ser restaurado.
- Axe, temas e viewports dependem desse ensaio e ficam com a proprietária.

## 9. Quality Gate

Executado em sequência em 08/12/2026, com o exit code real de cada passo (`scratchpad\gate.ps1`, logs por etapa).

| Passo | Exit | Resultado |
|---|---|---|
| `scripts/verify-foundation.ps1` | 0 | REQUIRED: PASS |
| `pnpm run typecheck` | 0 | sem erros |
| `pnpm run lint` | 0 | sem erros |
| `pnpm run test` (Vitest) | 0 | 28 arquivos, 226/226 |
| `pnpm run build` | 0 | `index-D37FLDd-.js` 382,28 kB (121,34 kB gzip); CSS 81,23 kB (13,70 kB gzip) |
| `prettier --check . --end-of-line auto` | 1 → 0 | a 1ª passagem apontou `contracts/openapi/inventory.v1.yaml`; corrigido em `89bb9d4`, a nova verificação deu exit 0 |
| `pnpm run openapi:lint` | 0 | descrições válidas, 20 avisos; o do novo contrato é `info-license`, como nos demais. Exit 0 de novo depois da formatação |
| `pnpm run tokens:check` | 0 | sem diferença |
| identity-service `mvnw -B verify` | 0 | 36 testes, 0 falhas, 0 ignorados |
| operations-service `mvnw -B verify` | 0 | 122 testes, 0 falhas, 0 ignorados |
| gateway `mvnw -B verify` | 0 | 25 testes, 0 falhas, 1 ignorado (`GatewayIdentityLiveIT`, exige `BRASEA_GATEWAY_LIVE=true`, ignorado também nas missões anteriores) |
| Playwright (padrão e ao vivo) | — | NOT APPLICABLE, seção 8 |

Não houve repetição de passo, exceto a nova verificação de formato e de OpenAPI depois da correção.

## 10. Ambiente

- O Docker Desktop tinha parado durante a missão (falha de socket antigo em `%LOCALAPPDATA%\Docker\run` e `docker-secrets-engine`, a mesma da ENG-014/015).
  - Correção: as pastas foram renomeadas para `*.stale-eng016` e `*.stale-eng016b`. Nada foi apagado e nenhum volume foi tocado.
  - Os contêineres `brasea-local` (postgres, keycloak, mailpit), que estavam no ar no início da sessão, foram iniciados de novo. O Kafka não foi iniciado.
- Maven e serviços rodaram com `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\brasea-afunix`, só na sessão.
- O formato foi conferido com `--end-of-line auto` por causa do `core.autocrlf=true` desta máquina.

## 11. Estado Git

Base `7509b03`. Commits:

| Commit | Mensagem |
|---|---|
| `948db22` | docs(engineering): register the approved ENG-016 mission |
| `a555506` | feat(contracts): define inventory management APIs |
| `ac691d9` | feat(identity): add inventory.count to the matrix 2026.12.08 |
| `1e38b3e` | feat(contracts): widen canonical stock decimals to 15 integer digits |
| `d043024` | feat(operations): add unit-scoped inventory with an immutable ledger |
| `939e446` | feat(gateway): route inventory reads and movements explicitly |
| `cce1bd6` | feat(web): add inventory balances and movements experience |
| `89bb9d4` | style(contracts): apply prettier to the inventory contract |

Migrations aplicadas não foram alteradas (operations V1–V3, identity V1–V6). A V4 é nova. Nenhum segredo foi versionado; as únicas senhas no diff são as descartáveis do Testcontainers já usadas pelos ITs existentes.

## 12. Limitações e decisões técnicas reversíveis

- Precisão: 6 casas na unidade canônica e até 15 dígitos inteiros no saldo. A tela mostra na unidade base até 9 casas.
- Reserva preparada e sempre 0; a reserva atômica chega com pedidos (ENG-020).
- O formulário lista até 100 ingredientes por unidade numa única página. Acima disso, será preciso busca no seletor.
- O período do histórico usa a meia-noite local do navegador.
- O operations-service não emite evento; Outbox/Kafka continuam fora.
- Validação visual, axe e fluxo real com os quatro papéis ficam com a proprietária (seção 8).
