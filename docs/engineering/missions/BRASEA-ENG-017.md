# MISSÃO BRASEA-ENG-017 — Recipe Management (fichas técnicas)

> **Status: RASCUNHO com propostas.** Preparado em 09/12/2026 a partir dos documentos do repositório, seguindo o formato da ENG-016. Os pontos de regra de negócio sem fonte oficial estão na seção 18 como **propostas**; a execução segue essas propostas até a proprietária confirmar ou ajustar. Product Bible e PRD não foram recuperados.

## 1. Missão

Entregar a gestão de fichas técnicas (receitas) no operations-service: cadastro da receita, composição por ingredientes com quantidades exatas, rendimento, versões imutáveis publicadas e vínculo com o produto do catálogo, com isolamento por organização, autorização, idempotência e auditoria. Interface no Management autenticado.

Fontes:
- Architecture Bible / `docs/architecture/ARCHITECTURE.md`: "Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional"; entidade `Recipe`; "Pedido confirmado preserva preço e versão de receita".
- `docs/architecture/CONTRACTS-DRAFT.md`: `POST /recipes/{id}/versions`.
- Design System Bible: componente de assinatura *Recipe Editor*; padrão *Structured Editor* para "cadastros e fichas técnicas".
- UX Blueprint: MGT-008 Listagem de fichas técnicas, MGT-009 Editor de ficha técnica; "Cozinha consulta produção e fichas autorizadas".
- `ROADMAP.md`: ENG-017 = receitas, depois custo (ENG-018), cardápio (ENG-019) e pedidos (ENG-020).

## 2. Modo e regras gerais

- EXECUTION, seguindo `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md` e `.cursor/rules/`.
- Push da branch e PR para `main` autorizados (09/12/2026, "prossiga com o roadmap"); **sem merge nem deploy** sem nova autorização.
- Preservar arquivos não rastreados e volumes Docker. Não alterar migrations aplicadas (operations V1–V4, identity V1–V6+).
- Sem atualização de dependências. Restaurar qualquer configuração temporária do Keycloak.
- Commits incrementais em Conventional Commits; revisar diff e procurar segredos antes de cada commit.

## 3. Preflight

1. `git status`, branch e últimos commits. Base: `main` em `0771d0a` (ENG-015 e ENG-016 mergeadas). `git fetch` e confirmar.
2. Branch: `feat/eng-017-recipe-management`.
3. Confirmar versões da stack sem atualizar.
4. Cuidados desta máquina: `JAVA_TOOL_OPTIONS` (AF_UNIX), portas 5173/4173 (usar 5174/4174), sockets antigos do Docker, CRLF no `format:check`.
5. Docker com PostgreSQL e Keycloak saudáveis para os testes Testcontainers/IT. Se algo bloquear, parar e reportar.

## 4. Fronteiras de domínio

- Novo módulo `dev.emilabs.brasea.operations.recipes` (hexagonal: `domain`, `application/{port,usecase}`, `adapter/{in/web,out/persistence}`), mesmo banco e transação. Sem novo serviço.
- Dependências permitidas: `recipes` → API pública de `ingredients` (id, dimensão, unidade base, status, nome) e → API pública de `catalog` (id do produto, status, nome), por portas/named interfaces. `ingredients`, `catalog` e `inventory` **não** dependem de `recipes`. Verificar com Modulith e ArchUnit.
- Reutilizar `AuthorizedWork`, `RequestFingerprint`, `Clock`, `Quantity`/`MeasurementUnit`. Não duplicar.
- Fora: custo (ENG-018), cardápio (ENG-019), reserva/consumo por pedido (ENG-020).

## 5. Modelo de domínio

### 5.1 Recipe (ficha técnica)
- Pertence à organização (não por unidade; proposta P1).
- Campos: nome (único por organização, case-insensitive), descrição opcional, produto vinculado opcional, status `ACTIVE`/`ARCHIVED`, versão corrente publicada, rascunho, `version` otimista.
- Vínculo com produto: no máximo **uma receita ativa por produto** (proposta P2). Produto arquivado não pode ser vinculado. Receita sem produto é permitida (preparo base para futura composição).

### 5.2 RecipeVersion (versão imutável)
- Uma receita tem um **rascunho editável** e versões **publicadas imutáveis** numeradas 1, 2, 3… (proposta P3). Publicar copia o rascunho para nova versão e a torna corrente. Versões anteriores ficam consultáveis, nunca editadas nem excluídas (base para "pedido preserva versão de receita").
- Conteúdo: rendimento, itens, modo de preparo, observações.
- **Rendimento** (P4): quantidade positiva + unidade de rendimento: porções (`PORTION`, inteiro) ou uma unidade de medida (g, kg, mL, L, un), em decimal exato.
- **Itens**: ingrediente + quantidade + unidade informada compatível com a dimensão (400 `INCOMPATIBLE_UNIT`), convertida exatamente para a canônica e guardada também como informada. Quantidade > 0; COUNT só inteiro (400 `INVALID_QUANTITY`); até 6 casas em MASS/VOLUME. Ingrediente não repetido na mesma versão (400 `DUPLICATE_INGREDIENT`). Ordem de exibição preservada. Pelo menos 1 item para publicar (422/409 `RECIPE_EMPTY`). Limite proposto: 100 itens.
- **Fator de correção/perda** fica fora (P5); entra com custo na ENG-018 se a proprietária quiser.
- **Sub-receitas** (receita como item de outra) fora (P6).
- **Ingrediente arquivado** (P7): não pode entrar em rascunho/publicação nova (409 `INGREDIENT_ARCHIVED`); versões já publicadas continuam válidas e mostram o selo "arquivado".
- **Modo de preparo** (P8): lista ordenada de passos em texto curto (máx. 50 passos × 1000 caracteres) e observações. Sem fotos nem tempo de preparo nesta missão.

## 6. Persistência

- `V5__recipes.sql`. Não alterar V1–V4.
- Tabelas: `recipes`, `recipe_versions`, `recipe_version_items`, `recipe_version_steps`, `recipe_drafts` (ou rascunho como versão `status = DRAFT` única por receita; escolha reversível registrada), `recipes_audit`, `recipes_idempotency`.
- Chaves compostas com `organization_id`; FK para `ingredients` e `products` na mesma organização.
- Índice único parcial: um produto por receita ativa; nome único por organização.
- Versões publicadas imutáveis no banco: `operations_app` sem UPDATE/DELETE em versões, itens e passos publicados.
- `CHECK` de quantidade > 0 e rendimento > 0.

## 7. RLS e grants

- RLS `ENABLE` + `FORCE` em todas as tabelas novas, `USING` e `WITH CHECK`, GUCs transaction-local como na ENG-015.
- Grants mínimos por coluna; sem `BYPASSRLS`. Teste direto de RLS com o papel de runtime.

## 8. Autorização (proposta P9)

- Novas permissões na matriz técnica `2026.12.09` do Identity:
  - `recipes.read`: OWNER, MANAGER e KITCHEN ("Cozinha consulta fichas autorizadas");
  - `recipes.manage`: somente OWNER;
  - CASHIER: nenhuma.
- Escopo: receitas são da organização; MANAGER e KITCHEN leem as receitas da organização a que estão vinculados (sem filtro por unidade).
- Decisão do Identity em cada caso de uso; Identity indisponível: 503, nada gravado. Atualizar `RolePermissions`, `BusinessPermission`, testes e README do identity.

## 9. Contratos (antes da implementação)

`contracts/openapi/recipes.v1.yaml`, validado no `pnpm openapi:lint`:
- `GET …/recipes` paginado: busca, status, produto vinculado (com/sem), ordenação por lista fechada.
- `POST …/recipes` (Idempotency-Key obrigatória); `GET …/recipes/{id}`; `PATCH …/recipes/{id}` (If-Match/ETag) para nome, descrição, produto; `POST …/recipes/{id}/archive` e `/restore`.
- `PUT …/recipes/{id}/draft` (If-Match) — rendimento, itens, passos.
- `POST …/recipes/{id}/versions` — publica o rascunho (Idempotency-Key).
- `GET …/recipes/{id}/versions` e `GET …/recipes/{id}/versions/{number}`.
- `GET …/recipes/summary` — indicadores reais (ativas, sem produto, produtos ativos sem receita).
- Erros problem+json com `code`: `RECIPE_NOT_FOUND`, `RECIPE_NAME_CONFLICT`, `PRODUCT_ALREADY_HAS_RECIPE`, `PRODUCT_NOT_FOUND`, `PRODUCT_ARCHIVED`, `INGREDIENT_NOT_FOUND`, `INGREDIENT_ARCHIVED`, `INCOMPATIBLE_UNIT`, `INVALID_QUANTITY`, `DUPLICATE_INGREDIENT`, `RECIPE_EMPTY`, `RECIPE_ARCHIVED`, `VERSION_CONFLICT`, `IDEMPOTENCY_*`, `ACCESS_DENIED`, `IDENTITY_UNAVAILABLE`.
- Sem eventos Kafka (ENG-022).

## 10. Gateway

Rotas explícitas por método (`operations-recipes-read`, `-write`), TokenRelay, CSRF nas escritas, negação por padrão; testes de rota e CSRF como na ENG-016.

## 11. Interface (Management autenticado)

- `/app/management/recipes`: Listagem de fichas técnicas (MGT-008) com indicadores reais, busca, filtros, ordenação, paginação, estados (carregando, vazio, erro, sem acesso, Identity fora).
- `/app/management/recipes/new` e `/app/management/recipes/:id`: Editor de ficha técnica (MGT-009) no padrão *Structured Editor*, usando o componente de assinatura *Recipe Editor* (criar em `packages/ui` com story e testes se não existir): cabeçalho, rendimento, tabela de itens com seletor de ingrediente (só ativos), unidades só da dimensão, quantidades em texto decimal pt-BR → string decimal (sem `Number` em cálculo), passos reordenáveis por teclado, botão "Publicar versão" com `ConfirmDialog`, histórico de versões só leitura.
- KITCHEN e MANAGER veem só leitura (sem botões de escrita).
- Navegação: seção no Management, catálogo do workspace e Command Palette, só com permissão. Na tela do produto, mostrar link para a ficha vinculada quando houver (somente leitura).
- Ember Editorial, claro e escuro. Sem custo, margem ou preço calculado na tela.

## 12. Testes

- Domínio: conversão exata, itens duplicados, COUNT inteiro, rascunho/publicação, imutabilidade das versões, rendimento.
- `RecipeIT` (Testcontainers, runtime `operations_app`): migrations e privilégios; upgrade V4→V5; CRUD, rascunho, publicação e histórico; produto único por receita ativa; ingrediente/produto arquivado; idempotência; If-Match; auditoria; matriz de papéis; isolamento entre organizações; RLS direto; UPDATE/DELETE negados em versões publicadas; Identity indisponível.
- Arquitetura: `recipes` → `ingredients`/`catalog` só pela API pública; sem ciclos.
- Identity: testes da nova matriz.
- Vitest: API client, editor, validação, permissões, estados.
- Regressão: `CatalogIT`, `IngredientIT`, `InventoryIT`.

## 13. E2E real

**Não executar nesta missão** (instrução da proprietária, 09/12/2026: ela testa manualmente). Registrar NOT EXECUTED. Pode-se escrever o spec `recipes-live.spec.ts` sem rodá-lo, registrando isso.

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
| CA-01 | Branch a partir de `main` 0771d0a, versões confirmadas |
| CA-02 | Módulo `recipes` hexagonal, Modulith e ArchUnit |
| CA-03 | Itens em decimal exato, unidade compatível, sem float |
| CA-04 | Rascunho editável e versões publicadas imutáveis (domínio e banco) |
| CA-05 | Vínculo com produto conforme decisão P2 |
| CA-06 | V5 com RLS ENABLE+FORCE e grants mínimos; V1–V4 intactas |
| CA-07 | Idempotência, If-Match e auditoria |
| CA-08 | Autorização `recipes.read`/`recipes.manage` na nova matriz |
| CA-09 | Isolamento entre organizações |
| CA-10 | Contrato antes da implementação; rotas no gateway |
| CA-11 | UI MGT-008/009 com estados, claro/escuro, responsiva |
| CA-12 | Quality Gate com exit codes (sem E2E) |
| CA-13 | Sem custo, sub-receita, fator de perda, reserva, Kafka ou novo serviço |

## 16. Relatório

`docs/engineering/reports/BRASEA-ENG-017-RPT.md` com matriz de critérios, comandos e evidências reais, falhas e correções, decisões reversíveis e estado Git. Copiar esta missão para `docs/engineering/missions/BRASEA-ENG-017.md`. Atualizar `CURRENT_STATE.md`, `ROADMAP.md`, `contracts/README.md` e READMEs dos serviços.

## 17. Restrições

Fora: custo e valor (ENG-018), cardápio (ENG-019), pedidos/reserva/consumo (ENG-020), Kafka/Outbox (ENG-022), fornecedores, fiscal, Bloom, Analytics. Sem dados fictícios; sem float; sem ampliar permissões além da P9.

## 18. Propostas para a proprietária (seguidas até confirmação)

- **P1** Receitas pertencem à organização (não por unidade).
- **P2** Vínculo opcional com produto do catálogo; no máximo uma receita ativa por produto.
- **P3** Rascunho editável + versões publicadas imutáveis e numeradas.
- **P4** Rendimento em porções (inteiro) ou em unidade de medida (decimal exato).
- **P5** Fator de correção/perda fora (avaliar na ENG-018).
- **P6** Sub-receitas fora.
- **P7** Ingrediente arquivado não entra em versão nova; versões antigas ficam válidas.
- **P8** Modo de preparo como passos de texto; sem foto nem tempo.
- **P9** `recipes.read` para OWNER, MANAGER e KITCHEN; `recipes.manage` só OWNER; CASHIER sem acesso; matriz `2026.12.09`.
