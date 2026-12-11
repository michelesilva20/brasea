# BRASEA-ENG-019 — Menu Management (cardápio por unidade) — Relatório de execução

Data: 11/12/2026. Modo: EXECUTION. Workspace: `C:\projetos\brasea`.

## 1. Identificação

- Branch: `claude/project-thread-vzips4`, o único nome autorizado para push nesta thread.
- **Empilhada na ENG-018**: parte de `origin/claude/project-thread-op6jiz` (`ef4cd7a`), que contém o PR 5 (ENG-018) sobre o PR 4 (ENG-017). `main` não contém a V5 nem a V6.
- Commits: `29645ec` (identity), `53cb94a` (contratos), `18b36ec` (operations), `beadfbd` (custo dos itens), `77a4c84` (gateway), `0009e8e` (web) `docs` com o ajuste de formato do contrato e este relatório.
- Sem merge, sem PR aberto por mim, sem deploy, sem push para `main`, sem force push.

## 2. Decisões da proprietária

P1 a P10 aprovadas em 11/12/2026 (cartão "Aprovar P1 a P10"): um cardápio por unidade; seções = categorias do catálogo com ordem por unidade; preço do catálogo com preço próprio opcional da unidade; produto sem ficha entra com aviso; disponibilidade manual; mudanças valem na hora; custo por porção, percentual e margem com o preço efetivo para quem vê custo; OWNER monta e precifica, MANAGER vê e pausa; arquivados saem e voltam com a configuração; fora combos, adicionais, horários, canais, promoções, fotos e cardápio público.

## 3. Contrato e Identity

- `contracts/openapi/menu.v1.yaml`, escrito antes da implementação: `GET …/units/{unitId}/menu` (busca, seção, disponibilidade; ETag = versão da estrutura), `/menu/summary`, `/menu/candidates`, `POST /menu/items` (Idempotency-Key, 1 a 50 produtos), `PATCH /menu/items/{itemId}` (If-Match; `unitPrice` nulo volta ao catálogo), `POST …/pause`, `…/resume`, `…/remove` (Idempotency-Key), `PUT /menu/order` (If-Match) e `GET …/menu-placements`.
- `contracts/openapi/costs.v1.yaml`: `GET …/menu-item-costs?unitId=` com `MenuItemCost`.
- Matriz `2026.12.11`: `menu.read` e `menu.availability` para OWNER e MANAGER; `menu.manage` só OWNER. KITCHEN e CASHIER sem cardápio.

## 4. Backend

- Módulo `menu` (Spring Modulith, hexagonal). Depende de `foundation` e só da interface nomeada `money` do catálogo; produtos, categorias e fichas são lidos por SQL SELECT sob RLS. ArchUnit cobre camadas, dependências e ausência de ponto flutuante.
- `V7__menu.sql`; V1–V6 intactas. Tabelas `menus` (versão da estrutura por unidade), `menu_sections`, `menu_items`, `menu_audit` e `menu_idempotency`. RLS ENABLE+FORCE por organização e unidade; inclusão, preço, retirada e ordem exigem `menu.manage`; `menu.availability` só altera disponibilidade e motivo (gatilho recusa o resto com 42501). Sem DELETE: retirada lógica, com índice único parcial de produto por unidade.
- Preço efetivo no servidor: preço da unidade ou do catálogo, `numeric(8,2)`, sem arredondamento (mais de duas casas: 400 `INVALID_PRICE`).
- Pausar, retomar ou repetir o mesmo preço não altera versão nem audita de novo. Reordenar exige a lista completa (400 `INVALID_MENU_ORDER`) e a versão do cardápio (412/428).
- Custo do item: reutiliza o cálculo da ENG-018 para a versão publicada da ficha ativa do produto e compara com o preço efetivo da unidade.

## 5. Gateway e interface

- `OperationsMenuRoute`: rotas explícitas por método (GET de leitura, POST de inclusão/pausa/retomada/retirada, PATCH de preço, PUT de ordem), TokenRelay e CSRF nas escritas, sem `**` e sem DELETE. `OperationsCostRoute` ganhou `/menu-item-costs`.
- `/app/management/menu` com `menu.read`: unidade do seletor do workspace; indicadores reais (itens, pausados, com preço da unidade, ativos fora do cardápio, sem ficha); busca, filtro por seção e disponibilidade; seções na ordem da unidade; preço efetivo com selo "preço da unidade" ou "preço do catálogo"; selo "sem ficha técnica"; estados de carregamento, vazio, erro, sem acesso, sessão expirada e Identity indisponível.
- OWNER: incluir produtos (candidatos com busca, até 50), preço da unidade (entrada pt-BR convertida para texto decimal sem `number`) e volta ao catálogo, retirada com confirmação, organização da ordem por arrastar ou pelos botões de subir e descer (teclado). MANAGER: pausar com motivo e retomar.
- Com `costs.read`: custo por porção, custo sobre o preço e margem por item.
- Produtos: coluna "Cardápios" (com `menu.read`) abre as unidades em que o produto está, somente leitura.
- Navegação de Management, catálogo do workspace e busca do workspace com "Cardápio" só para `menu.read`.

## 6. Quality Gate (11/12/2026, sequencial)

| Comando | Exit | Evidência |
|---|---|---|
| `operations-service: mvnw.cmd -B verify` | 0 | 189 testes (MenuIT 11, MenuDomainTest 4, CostingIT 13, ArchUnit 32) |
| `identity-service: mvnw.cmd -B verify` | 0 | 39 testes |
| `gateway: mvnw.cmd -B verify` | 0 | 32 testes, 1 ignorado (`GatewayIdentityLiveIT`); o 504 intermitente não se repetiu |
| `pnpm typecheck`, `pnpm lint`, `pnpm tokens:check` | 0 | |
| `pnpm openapi:lint` | 0 | 23 avisos de licença ausente |
| `pnpm format:check` | 1 | 147 arquivos, só CRLF da cópia de trabalho |
| `prettier --check . --end-of-line auto` | 0 | depois de formatar `costs.v1.yaml` (a primeira passada apontou a lista `required` longa) |
| `pnpm exec vitest run --maxWorkers=1` | 0 | 34 arquivos, 269 testes (menu: 13) |
| `pnpm build` e `pnpm build-storybook` | 0 | entrada 391,46 kB |
| `scripts/verify-foundation.ps1` | 0 | REQUIRED: PASS |

Maven com `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\brasea-afunix`, um serviço por vez. Playwright sem backend não foi executado: a suíte não cobre o cardápio.

- **E2E ao vivo: NOT EXECUTED**, por instrução da proprietária (ela testa manualmente). CI remoto: NOT APPLICABLE (não acompanhado).

## 7. Falhas e correções

- `CostingIT.v6UpgradesAnExistingV5Database` esperava uma migration até "latest", que agora inclui a V7; o alvo passou a ser a versão 6.
- `MenuIT.organizationsAndUnitsAreIsolated` recebia 403 em vez de 404 porque o auxiliar usava o caminho da organização A com o dono da B; o teste passou a chamar o caminho da própria organização B.
- O contrato citava 404 `UNIT_NOT_FOUND`, mas o operations-service responde 403 para unidade desconhecida ou não autorizada (decisão do Identity); o contrato foi corrigido antes do commit.
- `GatewayFoundationTest.authenticatedRouteReachesOnlyTheAllowlistedUpstream` falhou uma vez com 504 (tempo do upstream simulado) durante o desenvolvimento; repetido isolado, 9/9, e no gate completo passou.
- `prettier --check --end-of-line auto` apontou `costs.v1.yaml`; formatado, sem mudar o conteúdo.
- O cliente HTTP comum do Management tentava ler JSON em respostas 204; agora o 204 da retirada é um sucesso sem corpo.

## 8. Decisões reversíveis

- D1. Tabela `menus` com a versão da estrutura por unidade (ETag do GET e If-Match do PUT de ordem), criada na primeira inclusão.
- D2. Rota de custo `…/menu-item-costs?unitId=` (a missão sugeria `…/costs/menu-items`), no padrão das rotas de custo existentes.
- D3. Endpoints extras `…/menu/candidates` (só `menu.manage`) e `…/menu-placements` (organização inteira só para o OWNER; MANAGER informa a própria unidade).
- D4. Unidade desconhecida ou não autorizada responde 403, sem revelar se existe.
- D5. Pausar o que já está pausado, retomar o disponível ou repetir o preço não mudam versão nem auditoria; reordenar não muda a versão dos itens.
- D6. Seção nova entra no fim da ordem da unidade; item novo entra no fim da sua seção.
- D7. Retirar descarta o preço da unidade; incluir de novo começa com o preço do catálogo.

## 9. Riscos e limites

- R1. Pedidos ainda não existem: o preço efetivo e a pausa não têm efeito em venda até a ENG-020.
- R2. Arquivar um produto entre a leitura dos candidatos e a inclusão responde 409, como esperado; um arquivamento concorrente com o commit pode passar, como na ENG-017 (D8).
- R3. Os fluxos do cardápio não foram testados com Keycloak, gateway e serviços ligados juntos (sem E2E por decisão da proprietária).
- R4. Arrastar e soltar usa a API nativa do navegador; em toque, a reorganização é feita pelos botões.

## 10. Segredos e Git

Diff revisado antes de cada commit; nenhum segredo ou dado real. `infra/compose/.env` não foi lido. Arquivos não rastreados preservados.

## 11. Matriz de critérios

| Critério | Resultado |
|---|---|
| CA-01 | Atendido: base `ef4cd7a`, sem atualização de dependências |
| CA-02 | Atendido: módulo `menu` hexagonal, Modulith e ArchUnit (32/32) |
| CA-03 | Atendido: `menus` por unidade, seções = categorias, ordem por unidade (MenuIT) |
| CA-04 | Atendido: preço efetivo no servidor, `numeric(8,2)`, sem float (ArchUnit e testes) |
| CA-05 | Atendido: pausa/retomada por item e unidade com motivo |
| CA-06 | Atendido: arquivados somem das leituras e voltam com preço e ordem (MenuIT) |
| CA-07 | Atendido: V7 com RLS ENABLE+FORCE; V1–V6 intactas (testes de migração 1..7) |
| CA-08 | Atendido: Idempotency-Key, If-Match/ETag e `menu_audit` |
| CA-09 | Atendido: matriz `2026.12.11` (MembershipDomainTest) |
| CA-10 | Atendido: isolamento entre organizações e unidades (MenuIT) |
| CA-11 | Atendido: contrato antes do código; rotas explícitas no gateway |
| CA-12 | Atendido em testes (Vitest) e build; conferência visual claro/escuro e responsiva não executada nesta missão |
| CA-13 | Atendido: gate com exit codes; E2E NOT EXECUTED por decisão da proprietária |
| CA-14 | Atendido: sem pedido, POS, combos, adicionais, horários, canais, promoções, Kafka ou serviço novo |
