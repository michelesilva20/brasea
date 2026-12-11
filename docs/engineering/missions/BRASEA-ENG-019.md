# MISSÃO BRASEA-ENG-019 — Menu Management (cardápio por unidade)

> **Status: RASCUNHO com propostas.** Preparado em 11/12/2026 a partir dos documentos do repositório, no formato da ENG-017. Os pontos de regra de negócio sem fonte oficial estão na seção 18 como **propostas** (P1–P10); a execução segue essas propostas até a proprietária confirmar ou ajustar. Product Bible e PRD não foram recuperados.

## 1. Missão

Entregar o cardápio no operations-service: o que cada unidade vende, em que ordem e por qual preço, e se o item está disponível agora. O cardápio é a fonte que o pedido (ENG-020) e o POS vão ler. Isolamento por organização e unidade, autorização própria, idempotência, If-Match e auditoria. Interface no Management autenticado.

Fontes:
- `ROADMAP.md`: ENG-019 = cardápio, depois de receitas (ENG-017) e custo (ENG-018), antes de pedidos (ENG-020).
- `docs/architecture/ARCHITECTURE.md`: "Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional"; tenant = organização, unidade restringe o acesso.
- UX Blueprint: MGT-010 Categorias do cardápio; MGT-011/012 Produtos; POS-002 Catálogo de produtos; persona atendente com "Pedidos e disponibilidade"; UF-002 Inventory to Availability (reserva na confirmação, ENG-020).
- Design System Bible: POS "validar disponibilidade no servidor ao confirmar".
- ENG-014: o preço do produto é "preço de catálogo. Não é o preço final de cardápio".
- ENG-018: custo por porção e comparação com preço (C8: uma venda = uma porção).

## 2. Modo e regras gerais

- EXECUTION, seguindo `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md` e `.cursor/rules/`.
- **Empilhada na ENG-018**: parte da branch do PR 5 (`claude/project-thread-nn3uv4`, `0d9b553`), que por sua vez está sobre o PR 4 (ENG-017). Motivo: a migration nova é a V7 (V5 e V6 estão nos PRs 4 e 5), a matriz do Identity parte da `2026.12.10` e a P7 usa o custo da ENG-018. Se os PRs 4 e 5 forem mergeados antes, partir de `main`.
- Push da branch e PR autorizados pelo pedido "prossiga com o roadmap"; **sem merge nem deploy** sem nova autorização.
- Preservar arquivos não rastreados e volumes Docker. Não alterar migrations aplicadas (operations V1–V6, identity V1–V6).
- Sem atualização de dependências. Commits incrementais em Conventional Commits; revisar diff e procurar segredos antes de cada commit.

## 3. Preflight

1. `git status`, branch e últimos commits; `git fetch` e confirmar a base (`0d9b553` ou `main`, conforme a seção 2).
2. Confirmar versões da stack sem atualizar.
3. Cuidados desta máquina: `JAVA_TOOL_OPTIONS` (AF_UNIX), portas 5173/4173 (usar 5174/4174), sockets antigos do Docker, CRLF no `format:check`.
4. Docker com PostgreSQL e Keycloak saudáveis para Testcontainers/IT. Se algo bloquear, parar e reportar.

## 4. Fronteiras de domínio

- Novo módulo `dev.emilabs.brasea.operations.menu` (hexagonal: `domain`, `application/{port,usecase}`, `adapter/{in/web,out/persistence}`), mesmo banco e transação. Sem novo serviço.
- Dependências permitidas: `menu` → API pública de `catalog` (produto, categoria, status, preço base) e `foundation`. A leitura de custo (P7) fica no módulo `costing`, que já lê por SQL só SELECT; `menu` não depende de `costing` nem de `recipes`. `catalog`, `recipes`, `inventory` e `costing` não dependem de `menu`. Verificar com Modulith e ArchUnit.
- Reutilizar `AuthorizedWork`, `RequestFingerprint`, `Clock`, `Money`. Não duplicar.
- Fora: pedido, reserva, baixa e disponibilidade automática por estoque (ENG-020), Kafka/Outbox (ENG-022).

## 5. Modelo de domínio

### 5.1 Cardápio da unidade (P1)
- Um cardápio por unidade operacional, criado vazio na primeira escrita. Sem vários cardápios por horário ou canal.
- Seções = categorias do catálogo (P2). A unidade define a ordem das seções e a ordem dos itens dentro de cada seção.

### 5.2 Item do cardápio
- Produto do catálogo + unidade. No máximo um item por produto por unidade.
- Só produto **ativo** entra (409 `PRODUCT_ARCHIVED`). Receita publicada **não** é exigida (P4); a tela mostra o selo "sem ficha técnica".
- **Preço** (P3): sem preço próprio, o item usa o preço base do catálogo, e acompanha suas mudanças. Com preço próprio da unidade, vale o da unidade. BRL, 0,01 a 999.999,99, sem arredondamento, `BigDecimal`.
- **Disponibilidade** (P5): `AVAILABLE` ou `PAUSED` (esgotado/pausado), com motivo opcional curto. Manual. Não lê estoque.
- **Visibilidade no cardápio**: item retirado do cardápio é removido logicamente (fica na auditoria), não apagado fisicamente.
- Alterações valem na hora (P6). Sem rascunho nem versão publicada de cardápio; o preço praticado será guardado no pedido (ENG-020).

### 5.3 Produto ou categoria arquivados (P9)
- Produto arquivado sai do cardápio de todas as unidades na leitura (não aparece, não pode ser vendido). A configuração da unidade (preço, ordem) fica guardada e volta se o produto for restaurado.
- Categoria arquivada: mesmo comportamento para a seção.

### 5.4 Preço efetivo
- `effectivePrice = unitPrice ?? product.basePrice`, calculado no servidor e devolvido pela API junto com a origem (`UNIT` ou `CATALOG`). O navegador não calcula.

## 6. Persistência

- `V7__menu.sql`. Não alterar V1–V6.
- Tabelas: `menu_sections` (organização, unidade, categoria, posição), `menu_items` (organização, unidade, produto, posição, preço da unidade nulo, disponibilidade, motivo, removido, versão), `menu_audit`, `menu_idempotency`.
- Chaves compostas com `organization_id`; FK para produto e categoria na mesma organização; unidade validada pelo contexto do Identity.
- Únicos: (organização, unidade, produto) entre itens não removidos; (organização, unidade, categoria) nas seções.
- `CHECK` de preço (0,01 a 999.999,99, BRL), posição ≥ 0, motivo até 120 caracteres.
- Gatilho contra a corrida "arquivar produto × incluir no cardápio", como na ENG-014.

## 7. RLS e grants

- RLS `ENABLE` + `FORCE` em todas as tabelas novas, `USING` e `WITH CHECK`, por organização **e unidade**, GUCs transaction-local como na ENG-016.
- Grants mínimos por coluna; sem DELETE; sem `BYPASSRLS`. Teste direto de RLS com o papel de runtime.

## 8. Autorização (P8)

- Matriz técnica `2026.12.11` no Identity, acrescentando apenas:
  - `menu.read`: OWNER e MANAGER (MANAGER só nas unidades atribuídas);
  - `menu.manage`: somente OWNER (incluir/remover item, preço da unidade, ordem);
  - `menu.availability`: OWNER e MANAGER (pausar/reativar item na unidade atribuída).
  - CASHIER e KITCHEN: nada agora. O CASHIER ganha leitura na ENG-020, junto com o POS.
- Decisão do Identity em cada caso de uso; Identity indisponível: 503, nada gravado. Atualizar `RolePermissions`, `BusinessPermission`, testes e README do identity.

## 9. Contratos (antes da implementação)

`contracts/openapi/menu.v1.yaml`, validado no `pnpm openapi:lint`. Rotas sob a unidade (`…/units/{unitId}/menu`):
- `GET …/menu`: seções e itens em ordem, com preço efetivo, origem do preço, disponibilidade e selo "sem ficha técnica". Filtros: busca, seção, disponibilidade.
- `GET …/menu/summary`: indicadores reais (itens, pausados, com preço próprio, produtos ativos fora do cardápio, itens sem ficha técnica).
- `POST …/menu/items` (Idempotency-Key): incluir produto(s).
- `PATCH …/menu/items/{id}` (If-Match/ETag): preço da unidade (ou voltar ao do catálogo).
- `POST …/menu/items/{id}/pause` e `/resume` (Idempotency-Key): disponibilidade.
- `POST …/menu/items/{id}/remove` (Idempotency-Key).
- `PUT …/menu/order` (If-Match): ordem das seções e dos itens.
- Erros problem+json com `code`: `MENU_ITEM_NOT_FOUND`, `PRODUCT_NOT_FOUND`, `PRODUCT_ARCHIVED`, `CATEGORY_ARCHIVED`, `PRODUCT_ALREADY_ON_MENU`, `INVALID_PRICE`, `UNIT_NOT_FOUND`, `VERSION_CONFLICT`, `IDEMPOTENCY_*`, `ACCESS_DENIED`, `IDENTITY_UNAVAILABLE`.
- Custo (P7): `GET …/costs/menu-items?unitId=` no contrato `costs.v1.yaml` (só leitura, `costs.read`), com custo por porção, custo sobre o preço efetivo e margem.
- Sem eventos Kafka (ENG-022).

## 10. Gateway

Rotas explícitas por método (`operations-menu-read`, `-write`), TokenRelay, CSRF nas escritas, negação por padrão; nova rota GET de custo do cardápio; testes de rota e CSRF como na ENG-018.

## 11. Interface (Management autenticado)

- `/app/management/menu`: cardápio da unidade selecionada no seletor de contexto. Seções na ordem da unidade, itens com preço efetivo (selo "preço da unidade" ou "preço do catálogo"), disponibilidade, selo "sem ficha técnica". Indicadores reais, busca, filtros e estados (carregando, vazio, erro, sem acesso, Identity fora).
- Ações do OWNER: incluir produtos (seletor só de ativos fora do cardápio), definir/limpar preço da unidade, remover com `ConfirmDialog`, reordenar seções e itens por arrastar e por teclado.
- Ação do MANAGER: pausar/reativar na unidade atribuída. Demais controles ficam ocultos.
- Com `costs.read` (P7): colunas custo por porção, custo sobre o preço e margem, vindas do servidor.
- Tela de produto: mostrar em quais unidades o produto está no cardápio (só leitura).
- Navegação: seção "Cardápio" no Management, catálogo do workspace e Command Palette, só com `menu.read`.
- Ember Editorial, claro e escuro, responsiva. Valores pt-BR → string decimal, sem `Number` em cálculo.

## 12. Testes

- Domínio: preço efetivo, preço da unidade × catálogo, disponibilidade, ordem, produto/categoria arquivados.
- `MenuIT` (Testcontainers, runtime `operations_app`): migrations e privilégios; upgrade V6→V7; inclusão, preço, pausa, remoção e ordem; produto arquivado e restaurado; idempotência; If-Match; auditoria; matriz de papéis; MANAGER fora da unidade atribuída; isolamento entre organizações e unidades; RLS direto; DELETE negado; Identity indisponível.
- `CostingIT`: custo do item com preço da unidade.
- Arquitetura: `menu` → `catalog` só pela API pública; sem ciclos.
- Identity: testes da nova matriz.
- Vitest: API client, tela do cardápio, validação de preço, permissões, estados.
- Regressão: `CatalogIT`, `IngredientIT`, `InventoryIT`, `RecipeIT`, `CostingIT`.

## 13. E2E real

**Não executar nesta missão** (instrução da proprietária, 09/12/2026: ela testa manualmente). Registrar NOT EXECUTED.

## 14. Quality Gate (sequencial, registrar exit codes)

1. `.\mvnw.cmd -B verify` em operations, identity e gateway.
2. `pnpm typecheck`, `pnpm lint`, `pnpm format:check` (registrar CRLF), `pnpm tokens:check`, `pnpm openapi:lint`.
3. `pnpm exec vitest run --maxWorkers=1`.
4. `pnpm build` e `pnpm build-storybook`.
5. `scripts/verify-foundation.ps1`.
Playwright/E2E: NOT EXECUTED por decisão da proprietária. CI remota: NOT APPLICABLE (não acompanhar).

## 15. Critérios de aceitação

| ID | Critério |
|---|---|
| CA-01 | Branch na base da seção 2, versões confirmadas |
| CA-02 | Módulo `menu` hexagonal, Modulith e ArchUnit |
| CA-03 | Um cardápio por unidade, seções = categorias, ordem por unidade |
| CA-04 | Preço efetivo no servidor (unidade ou catálogo), decimal exato |
| CA-05 | Disponibilidade manual por item e unidade |
| CA-06 | Produto/categoria arquivados fora do cardápio, configuração preservada |
| CA-07 | V7 com RLS ENABLE+FORCE por organização e unidade; V1–V6 intactas |
| CA-08 | Idempotência, If-Match e auditoria |
| CA-09 | `menu.read`/`menu.manage`/`menu.availability` na matriz `2026.12.11` |
| CA-10 | Isolamento entre organizações e unidades |
| CA-11 | Contrato antes da implementação; rotas no gateway |
| CA-12 | UI com estados, claro/escuro, responsiva; custo só com `costs.read` |
| CA-13 | Quality Gate com exit codes (sem E2E) |
| CA-14 | Sem pedido, POS, combos, adicionais, horários, canais, promoções, Kafka ou novo serviço |

## 16. Relatório

`docs/engineering/reports/BRASEA-ENG-019-RPT.md` com matriz de critérios, comandos e evidências reais, falhas e correções, decisões reversíveis e estado Git. Atualizar `CURRENT_STATE.md`, `ROADMAP.md`, `contracts/README.md` e READMEs dos serviços.

## 17. Restrições

Fora: pedidos, reserva, consumo e disponibilidade automática por estoque (ENG-020), POS, Kafka/Outbox (ENG-022), combos, adicionais e personalização (POS-003), horários e cardápios por turno, canais de venda (delivery, marketplaces), promoções, fotos, cardápio público/QR, fiscal, Bloom e Analytics. Sem dados fictícios; sem float; sem ampliar permissões além da P8; sem sugestão de preço.

## 18. Propostas para a proprietária (seguidas até confirmação)

- **P1** Um cardápio por unidade. Cada unidade escolhe o que vende; sem cardápios por horário ou canal nesta missão.
- **P2** As seções do cardápio são as categorias de produto que já existem (MGT-010 "Categorias do cardápio"). A unidade só define a ordem.
- **P3** O preço vem do catálogo; a unidade pode ter preço próprio por item. Sem preço próprio, mudar o preço do catálogo muda o do cardápio.
- **P4** Produto sem ficha técnica pode entrar no cardápio (ex.: bebida de revenda), com selo de aviso.
- **P5** "Disponível/pausado" é manual, por item e unidade. A disponibilidade automática pelo estoque fica para a ENG-020.
- **P6** Mudanças valem na hora, sem rascunho nem publicação do cardápio. O preço da venda fica guardado no pedido (ENG-020).
- **P7** Quem vê custo (dono e gerente) vê custo por porção, custo sobre o preço e margem de cada item com o preço da unidade.
- **P8** Dono monta o cardápio e define preços; gerente vê e pausa/reativa itens nas suas unidades; caixa e cozinha sem acesso agora (o caixa ganha leitura com o POS na ENG-020). Matriz `2026.12.11`.
- **P9** Produto ou categoria arquivados saem do cardápio de todas as unidades; se forem restaurados, voltam com o preço e a ordem que tinham.
- **P10** Fora desta missão: combos, adicionais, horários, delivery/canais, promoções, fotos e cardápio público.
