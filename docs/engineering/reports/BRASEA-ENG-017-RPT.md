# BRASEA-ENG-017 — Recipe Management (fichas técnicas) — Relatório de execução

Data: 09/12/2026. Modo: EXECUTION. Workspace: `C:\projetos\brasea`.

## 1. Identificação

- Branch local e de push: `claude/project-thread-e9m3kp`. O pedido do coordenador citava `claude/project-thread-e2mf57`; esta sessão só tem autorização de push para `claude/project-thread-e9m3kp`, então a branch foi criada a partir de `origin/claude/project-thread-e2mf57` (`93fdb18` = `main` `0771d0a` + commit da missão). Os commits são os mesmos; só o nome muda.
- Commits da missão (Conventional Commits): `98bfadd` (identity + contrato), `026ee7f` (operations), `691e468` (gateway), `8d14f5c` (web + Recipe Editor) e o commit de documentação que traz este relatório.
- Sem merge, sem deploy, sem push para `main`. Nenhum PR criado.

## 2. Status das propostas P1–P9

A missão em `docs/engineering/missions/BRASEA-ENG-017.md` continua com status RASCUNHO e seção 18 "Propostas para a proprietária". Um recado do coordenador informou que a proprietária aprovou P1–P9 em 09/12/2026 19:02 UTC e pediu para marcar a missão como aprovada; essa aprovação não chegou por mensagem direta da proprietária e a alteração do documento foi bloqueada pela política desta sessão. **Pendente: a proprietária confirmar P1–P9 e, se quiser, mudar o status da missão.** A implementação seguiu P1–P9 como escritas (a própria missão manda segui-las até a confirmação).

## 3. Contrato e Identity

- `contracts/openapi/recipes.v1.yaml` (novo, escrito antes da implementação) sob `/api/v1/operations/organizations/{organizationId}/recipes`: GET lista (page, size, search, status, product LINKED/UNLINKED, productId, sort), POST criação (Idempotency-Key), GET `/summary`, GET/PATCH `/{id}` (If-Match), POST `/{id}/archive` e `/{id}/restore` (If-Match), PUT `/{id}/draft` (If-Match), GET/POST `/{id}/versions` (POST com Idempotency-Key + If-Match) e GET `/{id}/versions/{n}`.
- Identity: matriz `2026.12.09` com `recipes.read` (OWNER, MANAGER, KITCHEN) e `recipes.manage` (OWNER). CASHIER sem acesso (P9). Teste de domínio novo.

## 4. Backend (operations-service)

- Módulo Spring Modulith `recipes` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}). Depende só da interface nomeada `measurement` de `ingredients`; leituras de ingrediente e produto por SQL no adapter, sob RLS. ArchUnit: ninguém depende de `recipes`; sem `float`/`double`.
- `V5__recipes.sql` (V1–V4 intactas): `recipes`, `recipe_draft_items`, `recipe_draft_steps`, `recipe_versions`, `recipe_version_items`, `recipe_version_steps`, `recipe_audit`, `recipe_idempotency`; unicidade `products (id, organization_id)` para FK composta; índice único parcial "uma ficha ativa por produto"; gatilhos de produto ativo e de ingrediente ativo e com unidade compatível. RLS ENABLE+FORCE em todas; escrita exige `brasea.permission = 'recipes.manage'`. Versões, itens e passos publicados: só SELECT e INSERT. DELETE só nas tabelas de rascunho.
- Domínio: rascunho editável e versões imutáveis numeradas (P3); rendimento PORTION inteiro ou unidade de medida decimal (P4); itens em decimal exato convertidos para G/ML/UNIT, UNIT inteiro, sem duplicados; ingrediente arquivado fora de versão nova (P7); passos de texto (P8).

## 5. Gateway

- `OperationsRecipeRoute`: rotas explícitas por método (`operations-recipes-read`, `-write`, `-update`, `-draft`), TokenRelay, sem `**`, sem DELETE.
- `GatewayFoundationTest`: CSRF provado em POST criação, PUT rascunho, PATCH e POST versões. `OperationsRecipeRouteTest` cobre caminhos dentro e fora do escopo.

## 6. Frontend

- `packages/ui`: componente de assinatura **Recipe Editor** (padrão Structured Editor) com story (`Operational/Recipe Editor`) e 3 testes. Rendimento, itens (só ingredientes ativos, unidades só da dimensão), passos reordenáveis por botões e por Alt + seta, observações e modo somente leitura sem controles de escrita.
- `/app/management/recipes` (MGT-008): seis indicadores reais do `/summary`, busca, filtros de status e produto, ordenação, paginação e estados (carregando, vazio, vazio com filtro, erro, sem acesso, sessão expirada, Identity fora).
- `/app/management/recipes/new` e `/:id` (MGT-009): dados da ficha (nome, descrição, produto), rascunho no Recipe Editor, "Salvar rascunho" (PUT com If-Match), "Publicar versão" com `ConfirmDialog` (Idempotency-Key + If-Match), histórico de versões e visualização de versão em modal somente leitura, arquivar/reativar. Quantidades digitadas em pt-BR viram texto decimal do contrato; nada passa por `Number`.
- MANAGER e KITCHEN: somente leitura. A KITCHEN não tem `management.access`, então as rotas de fichas ficam num layout próprio protegido por `recipes.read` (ver decisão D6).
- Navegação: item "Fichas técnicas" no Management, destino no catálogo do workspace e entrada na busca (Command Palette) só com `recipes.read`. Na listagem de produtos, coluna "Ficha técnica" com link para a ficha ativa vinculada (só leitura).
- Sem custo, margem ou preço calculado.

## 7. Quality Gate (sequencial, 09/12/2026)

`JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\brasea-afunix` na sessão.

| Comando | Exit | Evidência |
|---|---|---|
| `services/operations-service: mvnw.cmd -B verify` | 0 | 146 testes, 0 falhas (inclui RecipeIT 12, RecipeDomainTest 8, ArchUnit, regressão CatalogIT/IngredientIT/InventoryIT) |
| `services/identity-service: mvnw.cmd -B verify` | 0 | 37 testes, 0 falhas |
| `services/gateway: mvnw.cmd -B verify` | 0 | 27 testes, 0 falhas, 1 ignorado (`GatewayIdentityLiveIT`) |
| `pnpm typecheck` | 0 | |
| `pnpm lint` | 0 | |
| `pnpm format:check` | 1 | 149 arquivos acusados por CRLF na cópia de trabalho (`core.autocrlf=true`), problema de ambiente já conhecido |
| `prettier --check . --end-of-line auto` | 1 → 0 | a primeira passada acusou `packages/ui/src/index.ts`; formatado e repetido com exit 0 |
| `pnpm tokens:check` | 0 | |
| `pnpm openapi:lint` | 0 | 21 avisos (licença ausente nos contratos, como antes) |
| `pnpm exec vitest run --maxWorkers=1` | 0 | 31 arquivos, 239 testes |
| `pnpm build` | 0 | entrada 390,27 kB (gzip 123,47 kB) |
| `pnpm build-storybook` | 0 | |
| `scripts/verify-foundation.ps1` | 0 | REQUIRED: PASS |

Playwright/E2E: **NOT EXECUTED** por decisão da proprietária (09/12/2026), que testa manualmente. Nenhum spec ao vivo novo foi escrito. CI remota: NOT APPLICABLE (não acompanhada).

## 8. Falhas e correções durante a missão

- `yield` é identificador restrito em Java: métodos auxiliares renomeados para `yieldOf`.
- `SELECT … FOR SHARE` dentro dos gatilhos exigia a política de UPDATE das tabelas de produto e ingrediente (e portanto `catalog.manage`/`ingredients.manage`) e fazia o RecipeIT falhar com PRODUCT_NOT_FOUND/INGREDIENT_NOT_FOUND. Removido `for share`; o comentário da V5 registra a janela de corrida restante (ver D8).
- Docker Desktop estava parado com sockets antigos: as pastas `%LOCALAPPDATA%\Docker\run` e `docker-secrets-engine` foram renomeadas para `*.stale-eng017` (reversível: renomear de volta) e o Docker Desktop foi iniciado. Nenhum volume foi tocado.
- Testes Vitest: duas asserções do próprio teste ajustadas (texto "custo" aparece na descrição que declara a ausência de custo; mensagem de inteiro aparecia também na dica do rendimento).

## 9. Decisões reversíveis tomadas na execução

- D1. Rascunho guardado em tabelas próprias (`recipe_draft_*`) + colunas em `recipes`; DELETE só nelas.
- D2. Publicar exige If-Match além da Idempotency-Key.
- D3. Publicar rascunho igual à versão atual: 409 `RECIPE_UNCHANGED`. Sem rendimento ou sem itens: 409 `RECIPE_EMPTY`.
- D4. Rota de reativação chamada `/restore`; resumo inclui `publishedRecipes` e `unpublishedChanges`.
- D5. Histórico de versões paginado (20 por página; a tela mostra a primeira página).
- D6. Rotas web de fichas num layout próprio sob `/app/management/recipes`, protegido só por `recipes.read`, porque a KITCHEN não tem `management.access`. A entrada da busca é marcada `standalone` para aparecer à cozinha.
- D7. O seletor de ingredientes carrega até 1000 ativos (10 páginas de 100); a coluna "Ficha técnica" dos produtos olha as primeiras 100 fichas vinculadas ativas.
- D8. Gatilhos sem `FOR SHARE`: um arquivamento simultâneo de produto ou ingrediente pode passar entre a checagem e o commit. Fechar isso exige revisar as políticas de catálogo/ingredientes; fica para decisão.
- D9. Campos do editor exibem o decimal só com vírgula ("2500,25"), sem agrupar milhares, para não haver ambiguidade com o ponto.

## 10. Segredos e Git

Diffs revisados; nenhum segredo, token ou dado real. `infra/compose/.env` não foi lido nem alterado. Arquivos não rastreados preexistentes preservados.

## 11. Pendências para a proprietária

1. Confirmar P1–P9 (seção 2) e o status da missão.
2. Confirmar o nome da branch (`claude/project-thread-e9m3kp` em vez de `…-e2mf57`).
3. Teste manual das telas e do fluxo publicar/arquivar.
4. D8 (corrida nos gatilhos) e D7 (limites de carga) se quiser mudar.
