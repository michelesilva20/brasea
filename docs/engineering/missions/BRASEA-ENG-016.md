# MISSÃO BRASEA-ENG-016 — Inventory Management

> **Status: aprovada.** O rascunho foi preparado em 08/12/2026 a partir dos documentos do repositório. A proprietária respondeu às 19:27 UTC do mesmo dia: "ok com as propostas, 4- simm". As decisões estão consolidadas na seção 18. Os pontos que no rascunho estavam marcados "a confirmar" seguem a decisão registrada ali. A decisão 8 (inteiros na dimensão COUNT) não tinha proposta no rascunho; foi registrada pela sessão coordenadora ao consolidar a resposta.
>
> Product Bible e PRD não foram recuperados (ver `docs/README.md`). O restante cita a fonte.

## 1. Missão

Entregar a gestão de estoque de ingredientes no operations-service: posição de estoque, livro de movimentações e registro de movimentações autorizadas, com isolamento por organização e unidade, quantidades decimais exatas e auditoria. A interface fica no Management autenticado.

Fontes:
- Architecture Bible e `docs/architecture/ARCHITECTURE.md`: "Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional"; entidades `StockBalance` e `StockReservation`; "histórico de movimentos compensatórios"; "reserva condicional atômica, ordem estável de bloqueios e rollback integral".
- `docs/architecture/CONTRACTS-DRAFT.md`: `GET /inventory/balances` e `POST /inventory/movements`.
- `docs/design-system/DESIGN-SYSTEM.md`: "impedir estoque negativo, consumo duplicado e vazamento entre unidades".
- UX Blueprint: MGT-005 Posição de estoque, MGT-006 Movimentações de estoque, MGT-007 Registro de movimentação; "gerente confere estoque".
- `ROADMAP.md`: ENG-016 = estoque, antes de receitas (ENG-017), custo (ENG-018), cardápio (ENG-019) e pedidos (ENG-020).

## 2. Modo e regras gerais

- EXECUTION, seguindo `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md` e `.cursor/rules/`.
- Sem push, merge ou deploy sem autorização específica.
- Preservar os arquivos não rastreados da proprietária e os volumes Docker.
- Não alterar migrations aplicadas (operations V1–V3, identity V1–V6).
- Sem atualização de dependências sem necessidade comprovada e sem ferramentas globais.
- Restaurar qualquer configuração temporária do Keycloak.
- Commits incrementais em Conventional Commits; revisar o diff e procurar segredos antes de cada commit.

## 3. Preflight

1. `git status`, branch atual e últimos commits.
2. **Base:** o PR #2 (ENG-015) **não foi mergeado** em `main`. A ENG-016 parte de `feat/eng-015-ingredient-management` (tip atual `7509b03`). Se o PR #2 tiver sido mergeado quando a missão começar, partir de `main` atualizada e registrar o commit-base no relatório.
3. Branch: `feat/eng-016-inventory-management`.
4. Confirmar as versões da stack (Java 25, Spring Boot 4.2.0, Spring Modulith 2.2.0, ArchUnit 1.5.1, Testcontainers `postgres:18.7`, frontend da ENG-015) sem atualizar.
5. Ambiente desta máquina (`local-environment-quirks`):
   - `JAVA_TOOL_OPTIONS` para AF_UNIX;
   - portas 5173 e 4173 podem estar ocupadas (usar 5174 e 4174);
   - sockets antigos do Docker;
   - cópia de trabalho em CRLF afeta o `format:check`.
6. Docker com PostgreSQL, Keycloak e Mailpit saudáveis. Se algo bloquear, parar e reportar, sem simular.

## 4. Fronteiras de domínio

- Novo módulo `dev.emilabs.brasea.operations.inventory` (hexagonal: `domain`, `application/{port,usecase}`, `adapter/{in/web,out/persistence}`), no mesmo banco e limite transacional do operations-service. Não há novo microsserviço.
- Dependência permitida: `inventory` → API pública de `ingredients` (id, organização, dimensão, unidade base, status), por porta. `ingredients` não depende de `inventory`. Verificar com Modulith (named interfaces) e ArchUnit.
- Reutilizar `foundation.application` (`AuthorizedWork`, `RequestFingerprint`, `Clock`) e `Quantity`/`MeasurementUnit` do módulo de ingredientes. Não duplicar infraestrutura.
- Fora do módulo nesta missão: pedidos, receitas, custo e fornecedores.

## 5. Modelo de domínio

### 5.1 StockBalance (fonte: Architecture Bible)

- Uma posição por **organização + unidade de negócio + ingrediente**.
  - Fonte: "unidade operacional restringe o acesso" e "vazamento entre unidades"; decisão 1 da seção 18.
- Quantidade **em estoque** na unidade canônica da dimensão do ingrediente (g, mL, un), em `BigDecimal`/`NUMERIC`, com no máximo 6 casas como `Quantity`. Sem float.
- **Saldo nunca negativo** (fonte: DESIGN-SYSTEM, "impedir estoque negativo"). Uma saída maior que o saldo é recusada (409 `INSUFFICIENT_STOCK`).
- Versão otimista para leitura e concorrência; o saldo só muda por movimentação.

### 5.2 StockMovement (livro de movimentações)

- Append-only: nunca é editado nem excluído. A correção é feita por **movimento compensatório** (fonte: "histórico de movimentos compensatórios").
- Campos propostos: tipo; sinal; quantidade informada e unidade informada; quantidade convertida exatamente para a canônica; saldo resultante; motivo (texto curto); ator; correlation id; `occurred_at`; referência opcional ao movimento compensado.
- A unidade informada deve ser compatível com a dimensão do ingrediente (400 `INCOMPATIBLE_UNIT`). A conversão é exata (`Quantity.convertTo`).
- **Tipos de movimentação** (decisão 2 da seção 18):

  | Tipo | Sinal | Observação |
  |---|---|---|
  | `RECEIPT` (entrada) | + | Sem custo nem fornecedor nesta missão |
  | `ADJUSTMENT_IN` / `ADJUSTMENT_OUT` | + / − | Motivo obrigatório |
  | `LOSS` (perda/descarte) | − | Motivo obrigatório |
  | `COUNT` (contagem de inventário) | ± | Informa o saldo contado; o sistema gera a diferença como movimento |
  | `REVERSAL` (estorno) | inverso do original | Compensa um movimento anterior, uma única vez |

  Consumo e reserva por pedido ficam para a ENG-020 e não podem ser lançados manualmente.

### 5.3 StockReservation (fonte: Architecture Bible e invariantes do `AGENTS.md`)

- As invariantes oficiais são:
  - reserva atômica de todos os ingredientes;
  - consumo ao autorizar o início do preparo;
  - cancelar antes libera a reserva; depois do consumo não há reposição automática.
- Elas dependem de pedidos e receitas. A ENG-016 só deixa o saldo preparado: `available = on_hand − reserved`, com `reserved` sempre 0 até a ENG-020 (decisão 3).

### 5.4 Outras regras (decisões 5 a 9 da seção 18)

- **Lotes e validade (FEFO):** fora do escopo; o modelo não deve impedir a inclusão futura.
- **Estoque mínimo / ponto de reposição:** fora do escopo (os documentos citam "propostas de reposição" e `InventoryRiskDetected`, de Bloom e Analytics).
- **Ingrediente arquivado:** aceita saídas, perdas, contagem e estorno, e recusa entrada (409 `INGREDIENT_ARCHIVED`). O saldo continua visível.
- **Transferência entre unidades:** fora do escopo.
- **Data retroativa do movimento:** não permitida; `occurred_at` é o horário do servidor.
- **Precisão:** na dimensão COUNT, só inteiros (400 `INVALID_QUANTITY`); em MASS e VOLUME, até 6 casas na unidade informada.

## 6. Persistência

- Migration `V4__inventory.sql`. Não alterar V1–V3.
- Tabelas propostas: `stock_balances`, `stock_movements`, `inventory_audit` (se a própria movimentação não bastar como auditoria) e `inventory_idempotency`.
- Chaves compostas com `organization_id`, para que referências locais impeçam o cruzamento de tenants (fonte: Architecture Bible). FK para `ingredients` na mesma organização.
- Concorrência:
  - `SELECT … FOR UPDATE` no saldo;
  - em operações com vários ingredientes, ordem estável de bloqueios por `ingredient_id` (fonte: "ordem estável de bloqueios");
  - rollback integral em qualquer recusa.
- `CHECK (on_hand >= 0)` no banco, como defesa adicional à regra do domínio.

## 7. RLS e grants

- RLS `ENABLE` + `FORCE` em todas as tabelas novas, com `USING` e `WITH CHECK`.
- GUCs transaction-local como na ENG-015, mais `brasea.unit_id` quando o escopo for por unidade.
- `operations_app`:
  - `stock_movements`: `SELECT, INSERT` (sem UPDATE nem DELETE, porque é livro imutável);
  - `stock_balances`: `SELECT, INSERT, UPDATE` por coluna;
  - auditoria: `SELECT, INSERT`.
- Sem `BYPASSRLS`. Teste direto de RLS com o papel de runtime, como no `IngredientIT`.

## 8. Autorização

- As permissões já existem na matriz técnica desde a ENG-011:
  - `inventory.read`: OWNER e MANAGER;
  - `inventory.manage`: somente OWNER;
  - CASHIER e KITCHEN: nenhuma das duas.
- MANAGER exige unidade atribuída e só vê as próprias unidades.
- O MANAGER registra `COUNT` e `LOSS` nas unidades atribuídas (o UX Blueprint diz "gerente confere estoque"; decisão 4). A nova permissão mínima `inventory.count` (OWNER e MANAGER) entra numa nova versão da matriz, sem ampliar `inventory.manage`. `inventory.manage` (OWNER) cobre todos os tipos e o estorno.
- Decisão do Identity em cada caso de uso. Identity indisponível: 503, nada gravado.

## 9. Contratos (escritos antes da implementação)

- `contracts/openapi/inventory.v1.yaml`, validado no `pnpm openapi:lint`. Rotas propostas (proposta reversível: unidade no caminho ou em `unitId`):
  - `GET …/inventory/balances`: paginado; filtros por unidade, ingrediente, categoria de ingrediente, dimensão, status do ingrediente e busca; ordenação por lista fechada;
  - `GET …/inventory/balances/{ingredientId}`;
  - `GET …/inventory/summary`: indicadores reais (itens com saldo, itens zerados, movimentações no período);
  - `GET …/inventory/movements`: livro paginado, com filtros por ingrediente, tipo, período e ator;
  - `POST …/inventory/movements`: `Idempotency-Key` obrigatória;
  - `POST …/inventory/movements/{id}/reverse`: estorno.
- Erros em `application/problem+json` com `code`: `INSUFFICIENT_STOCK`, `INCOMPATIBLE_UNIT`, `INGREDIENT_NOT_FOUND`, `INGREDIENT_ARCHIVED`, `MOVEMENT_ALREADY_REVERSED`, `IDEMPOTENCY_CONFLICT`, `IDEMPOTENCY_KEY_REQUIRED`, `ACCESS_DENIED`, `BUSINESS_UNIT_NOT_AUTHORIZED`, `IDENTITY_UNAVAILABLE`.
- Eventos `StockReserved`, `StockConsumed` e `StockReservationReleased` estão no rascunho de contratos, mas Kafka/Outbox é a ENG-022: **não publicar eventos nesta missão.**

## 10. Gateway

- Rotas explícitas por método (`operations-inventory-read`, `-movements`), com TokenRelay, CSRF nas escritas e negação por padrão.
- Testes de casamento de rota e de CSRF, como na ENG-015.

## 11. Interface (Management autenticado)

- Telas:
  - `/app/management/inventory`: Posição de estoque (MGT-005);
  - `/app/management/inventory/movements`: Movimentações (MGT-006);
  - registro de movimentação em `Modal` (MGT-007).
- As rotas exigem `inventory.read`; as ações de escrita só aparecem com permissão.
- A unidade vem do seletor de contexto do cabeçalho, revalidada pelo servidor.
- Registro de movimentação:
  - React Hook Form + Zod;
  - as unidades oferecidas são só as da dimensão do ingrediente;
  - quantidade em texto decimal pt-BR convertida para string decimal, sem `Number` em cálculo;
  - mostra a prévia do saldo resultante calculada pelo servidor, ou nenhuma prévia; nada de cálculo em float no navegador.
- O estorno usa `ConfirmDialog`. Saída maior que o saldo mostra o erro do servidor e preserva o formulário.
- Indicadores reais, busca, filtros, ordenação, tabela ou cards, paginação; estados de carregamento, vazio, erro, acesso indisponível e Identity fora.
- Ember Editorial: Poppins, Brasa `#A92E23`, Terracota `#E46C42`, Creme `#F6E9D3`, Carvão `#242321`; claro e escuro.
- Componentes de assinatura do DS citados nos documentos: *Stock Indicator* e *Stock Pulse*. Reutilizar se existirem; senão, criar em `packages/ui` com story e testes. Sem fotos sem licença.
- Navegação: seções do Management, link no cabeçalho, catálogo do workspace e Command Palette, só com permissão.
- Sem custo, valor de estoque, margem ou fornecedor na tela, nem como fictícios.

## 12. Testes

- **Domínio:** conversão exata, saldo nunca negativo, contagem gerando diferença, estorno único, unidade incompatível.
- **`InventoryIT`** (Testcontainers, runtime `operations_app`):
  - migrations e privilégios; upgrade V3→V4;
  - entrada, saída, perda, contagem e estorno com saldo e auditoria;
  - `INSUFFICIENT_STOCK` sem gravação;
  - saídas concorrentes no mesmo saldo: nunca negativo, total coerente;
  - ordem de bloqueio sem deadlock em operações com vários ingredientes;
  - idempotência (repetição, conflito, concorrência);
  - livro imutável (UPDATE e DELETE negados ao papel de runtime);
  - matriz de papéis e unidade; isolamento entre organizações **e entre unidades**;
  - Identity indisponível sem escrita; RLS direto; ingrediente arquivado.
- **Arquitetura:** `inventory` → `ingredients` só pela API pública; sem ciclos.
- **Vitest:** API client, formulários, permissões, estados.
- **Regressão:** `CatalogIT` e `IngredientIT` continuam passando.

## 13. E2E real

- Mesmo padrão do `ingredients-live.spec.ts`: Keycloak, gateway BFF, Identity e Operations reais, sem fixtures, com `settle`/`capture`.
- Cenários:
  1. OWNER registra entrada, saída, perda, contagem e estorno; o saldo persiste depois do reload.
  2. Saída acima do saldo dá 409 e nada é gravado.
  3. Unidade incompatível dá 400.
  4. Replay idempotente.
  5. MANAGER: leitura só das unidades atribuídas, ações conforme a decisão da seção 8.
  6. CASHIER e KITCHEN: 403.
  7. Revogação com a sessão aberta.
  8. Isolamento entre organizações e entre unidades.
  9. Identity fora: "Contexto indisponível".
  10. Livro e auditoria conferidos no banco.
- axe no claro e no escuro; 8 viewports (1920, 1440, 1366, 1024, 768, 390, 375, 320) sem rolagem horizontal.
- Evidências em `docs/engineering/evidence/BRASEA-ENG-016/`.

## 14. Quality Gate (sequencial, registrar exit codes, testes ignorados e repetições)

1. `.\mvnw.cmd -B verify` em operations, identity e gateway.
2. `pnpm typecheck`, `pnpm lint`, `pnpm format:check` (registrar a situação de CRLF, como na ENG-015), `pnpm tokens:check`, `pnpm openapi:lint`.
3. `pnpm exec vitest run --maxWorkers=1`.
4. `pnpm exec playwright test --workers=1`, e o E2E ao vivo.
5. `pnpm build` e `pnpm build-storybook`.
6. `scripts/verify-foundation.ps1`.

CI remota: a proprietária pediu para não acompanhar a CI (08/12/2026). Registrar como NOT APPLICABLE, salvo nova instrução.

## 15. Critérios de aceitação (proposta)

| ID | Critério |
|---|---|
| CA-01 | Branch a partir da base correta (seção 3) e versões confirmadas |
| CA-02 | Módulo `inventory` hexagonal, verificado por Modulith e ArchUnit |
| CA-03 | Saldo por escopo confirmado, em decimal exato, nunca negativo (domínio e banco) |
| CA-04 | Livro append-only com estorno compensatório |
| CA-05 | Tipos de movimentação conforme a decisão da proprietária |
| CA-06 | V4 com RLS ENABLE+FORCE e grants mínimos; V1–V3 intactas |
| CA-07 | Concorrência: saídas concorrentes sem saldo negativo; ordem estável de bloqueios |
| CA-08 | Idempotência e auditoria |
| CA-09 | Autorização: `inventory.read`/`inventory.manage` e unidade; decisão sobre o MANAGER aplicada |
| CA-10 | Isolamento entre organizações e entre unidades |
| CA-11 | Contrato antes da implementação; rotas no gateway |
| CA-12 | UI MGT-005/006/007 com estados, axe, claro/escuro e 8 viewports |
| CA-13 | E2E real com papéis, revogação, isolamento, Identity fora e banco |
| CA-14 | Quality Gate completo com exit codes |
| CA-15 | Sem reserva por pedido, custo, fornecedor, lote, Kafka ou novo serviço, salvo decisão em contrário |

## 16. Relatório

`docs/engineering/reports/BRASEA-ENG-016-RPT.md`, com:
- matriz de critérios (PASS / FAIL / BLOCKED / NOT APPLICABLE);
- comandos e evidências reais;
- falhas e correções; decisões reversíveis;
- estado Git (base, HEAD, commits) e estado dos serviços.

Atualizar `CURRENT_STATE.md`, `ROADMAP.md` e o README do operations-service.

## 17. Restrições

- Fora do escopo: receitas (ENG-017), custo e valor de estoque (ENG-018), cardápio (ENG-019), pedidos, reserva e consumo por pedido (ENG-020), Kafka/Outbox (ENG-022), fornecedores e compras, fiscal, Bloom e Analytics.
- Sem dados de estoque, custo ou margem fictícios; sem float em quantidade; sem ampliar permissões sem decisão.
- Não duplicar `Quantity` nem a fundação de autorização.
- Se Docker, Keycloak ou as portas bloquearem, parar e reportar.

## 18. Decisões da proprietária (08/12/2026)

1. **Saldo por unidade de negócio** (organização + unidade + ingrediente).
2. **Tipos:** `RECEIPT`, `ADJUSTMENT_IN`, `ADJUSTMENT_OUT`, `LOSS`, `COUNT` e `REVERSAL`. O consumo por pedido fica na ENG-020.
3. **Reserva:** só preparar o saldo (`available = on_hand − reserved`, com `reserved = 0`). Sem reserva por pedido.
4. **MANAGER** registra `COUNT` e `LOSS` nas unidades atribuídas, com uma permissão nova e mínima (`inventory.count`) em nova versão da matriz, sem ampliar `inventory.manage`.
5. Lotes e validade: fora do escopo.
6. Estoque mínimo e ponto de reposição: fora do escopo.
7. Ingrediente arquivado aceita saídas, perda, contagem e estorno, e recusa entrada (409 `INGREDIENT_ARCHIVED`).
8. Na dimensão COUNT (unidade `UNIT`), as quantidades são somente inteiras.
9. Sem transferência entre unidades e sem data retroativa: `occurred_at` é o horário do servidor.
