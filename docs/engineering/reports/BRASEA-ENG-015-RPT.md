# BRASEA-ENG-015 — Ingredient Management — Relatório de execução

Data: 03/12/2026. Modo: EXECUTION. Workspace: `C:\projetos\brasea`.

## 1. Identificação

- Branch: `feat/eng-015-ingredient-management`, criada a partir de `647170d` (base que contém a ENG-014).
- Commits de código e testes: 18, de `37befcb` a `5236622` (lista na seção 15). O commit de documentação que registra este relatório vem em seguida.
- Sem push, merge ou deploy.

## 2. Escopo entregue

- Módulo `dev.emilabs.brasea.operations.ingredients` no operations-service (hexagonal: `domain`, `application/{port,usecase}`, `adapter/{in/web,out/persistence}`), verificado por Spring Modulith e ArchUnit.
- Agregados `Ingredient` e `IngredientCategory`, com ciclo de vida ACTIVE/ARCHIVED (arquivar e reativar, sem exclusão).
- Fundação de medição:
  - `MeasurementDimension`: MASS, VOLUME e COUNT;
  - `MeasurementUnit`: MG, G, KG, ML, L e UNIT, com fator decimal exato para a unidade canônica (g, mL, un);
  - `Quantity` em `BigDecimal`, com no máximo 6 casas e conversão exata (`multiply`/`divide` sem arredondamento, sem `float`/`double`).
  - A dimensão é imutável depois da criação. A unidade base muda apenas dentro da mesma dimensão.
- Permissões mínimas na matriz técnica `2026.12.03` do identity-service:
  - `ingredients.read`: OWNER, e MANAGER com unidade atribuída;
  - `ingredients.manage`: somente OWNER;
  - CASHIER e KITCHEN não recebem nenhuma das duas.
- Migration `V3__ingredients.sql`:
  - tabelas `ingredient_categories`, `ingredients`, `ingredient_audit` e `ingredient_idempotency`;
  - RLS `ENABLE` + `FORCE`, grants mínimos sem DELETE e auditoria somente `SELECT, INSERT`;
  - V1 e V2 intocadas (o `git diff 647170d..HEAD` nas migrations mostra só a V3).
- Idempotência durável (`Idempotency-Key`) e concorrência otimista (`If-Match`/`ETag`, 428 sem precondição, 412 com versão antiga).
- Auditoria transacional por mudança: ator, correlation id e campos alterados, sem payload nem tokens.
- Contrato `contracts/openapi/ingredients.v1.yaml`, escrito antes da implementação (commit `37befcb`).
- Gateway: rotas explícitas por método (`operations-ingredients-read`, `-create` e `-update`), com TokenRelay, CSRF e negação por padrão.
- Interface:
  - `/app/management/ingredients` e `/app/management/ingredient-categories`, ambas protegidas por `ingredients.read`;
  - navegação de seções do Management, link no cabeçalho, catálogo do workspace e Command Palette, mostrados somente com permissão.
- Correções da seção 18, cada uma em commit próprio (seção 6).

Fora do escopo e não implementado: estoque, receitas, custos, fornecedores, quantidade em estoque, margem, fotos e novo microsserviço. A interface não mostra estoque, custo ou margem fictícios.

## 3. Versões confirmadas

Java Temurin 25.0.4.1 LTS, Spring Boot 4.2.0, Spring Modulith 2.2.0, ArchUnit 1.5.1, Testcontainers com `postgres:18.7`, Maven Wrapper 3.10.2. Frontend sem dependência nova: React 19.3.1, Vite 8.4.0, React Hook Form 7.92.0, Zod 4.6.7, Vitest 5.1.2, Playwright 1.65.1 e Storybook 10.6.9. Nenhuma dependência foi atualizada.

## 4. Backend

- A fundação compartilhada foi extraída do catálogo para `foundation.application` (`AuthorizedWork`, `RequestFingerprint` e `Clock` configurado), em vez de ser duplicada (commit `201edb2`). O catálogo da ENG-014 passou a usá-la sem mudar de comportamento: `CatalogIT` 15/15.
- Fluxo de cada caso de uso:
  1. decisão do Identity (`ingredients.read` ou `ingredients.manage`);
  2. transação;
  3. GUCs transaction-local (`brasea.organization_id`, `brasea.profile_id` e `brasea.permission`);
  4. SQL JDBC explícito.
- As políticas RLS exigem organização e, para escrita e auditoria, a permissão `ingredients.manage` no GUC.
- Regras de dimensão:
  - criação com unidade de outra dimensão: 400 `INCOMPATIBLE_UNIT`;
  - PATCH com unidade de outra dimensão: 409 `MEASUREMENT_DIMENSION_IMMUTABLE`;
  - `measurementDimension` não é aceito no corpo do PATCH.
- Categoria:
  - arquivar com ingrediente ativo: 409 `INGREDIENT_CATEGORY_IN_USE`;
  - categoria arquivada não recebe ingrediente;
  - categoria de outra organização: 404 `INGREDIENT_CATEGORY_NOT_FOUND`.
- Código opcional, único por organização e salvo em maiúsculas; nome único por organização.
- Listagem paginada com busca literal (`%` e `_` escapados), filtros (categoria, dimensão, unidade e status) e ordenação por lista fechada. `GET …/ingredients/summary` traz os indicadores reais.

## 5. Contrato e gateway

- `ingredients.v1.yaml` valida no `pnpm openapi:lint` (0 erros).
- Gateway:
  - leitura em `/ingredients`, `/ingredients/summary`, `/ingredients/*`, `/ingredient-categories` e `/ingredient-categories/*`;
  - POST em criação, `archive` e `reactivate`;
  - PATCH em item.
- `OperationsIngredientRouteTest` cobre o casamento de rotas e `GatewayFoundationTest` exige CSRF nas escritas.

## 6. Correções da seção 18

| Item | Commit | Correção |
|---|---|---|
| 18.1 Ícone do `SearchInput` sobre o rótulo | `43327ab` | `Input` marca `data-leading` e o rótulo flutuante começa depois do ícone. O teste do DS cobre o atributo. |
| 18.2 Carregamento indefinido com Identity fora | `4eecedb` | `gateState` passa a distinguir loading, allowed, denied, unavailable e expired. Com Identity fora, aparece "Contexto indisponível" com "Tentar de novo"; com a sessão expirada, "Sessão expirada". Verificado ao vivo (`identity-indisponivel.png`). |
| 18.3 Capturas antes do fim das animações | `1e98fb0` | `e2e/support/evidence.ts`: `settle()` espera as fontes e as animações finitas; `capture()` só fotografa depois disso. Usado nos ensaios ao vivo da ENG-014 e da ENG-015. |

## 7. Frontend

- Cliente HTTP do Management compartilhado (`management/api.ts`): escopo, falhas tipadas, `If-Match`, `Idempotency-Key` e `AbortSignal`. O catálogo passou a usá-lo sem mudar de comportamento.
- Ingredientes:
  - seis indicadores reais (total, ativos, categorias ativas e ativos por massa, volume e contagem);
  - busca por nome ou código, filtros de categoria, dimensão, unidade base (restrita à dimensão escolhida) e status;
  - ordenação, tabela ou cards (preferência em `brasea.ingredients.view`) e paginação;
  - estados de carregamento, vazio, erro e acesso indisponível.
- Formulários em `Modal`, com React Hook Form e Zod:
  - a dimensão restringe a unidade e volta à unidade canônica quando muda;
  - na edição, a dimensão fica somente leitura e não vai no PATCH;
  - a chave de idempotência é reaproveitada para o mesmo conteúdo.
- O arquivamento usa `ConfirmDialog`. Uma categoria com ingredientes ativos mostra a explicação em vez de arquivar.
- Ember Editorial: Poppins e a paleta Brasa, Terracota, Creme e Carvão por tokens; claro e escuro.
- O registro autenticado está em `workspace/catalog.ts` (`managementSections`). O `registry.ts` da pré-visualização não foi alterado.
- Storybook: `Plataforma/Management/Ingredientes`, com fixtures declaradas como demonstração.

## 8. Testes automatizados

| Conjunto | Resultado |
|---|---|
| `MeasurementTest` | 7/7 |
| `IngredientDomainTest` | 9/9 |
| `IngredientIT` (Testcontainers, runtime `operations_app`) | 16/16 |
| `OperationsArchitectureTest` (Modulith + ArchUnit) | 16/16 |
| `CatalogIT` (regressão ENG-014) | 15/15 |
| Operations total | 91/91 |
| Identity total | 35/35 |
| Gateway total | 23 executados, 1 ignorado (`GatewayIdentityLiveIT`, ensaio ao vivo desligado por padrão) |
| Vitest | 213/213 em 26 arquivos |
| Playwright (suíte padrão) | 66/66 |
| E2E ao vivo `ingredients-live.spec.ts` | 1/1 |

`IngredientIT` cobre:
- migrations e privilégios; upgrade V2→V3;
- ciclo com auditoria e versões; regras de dimensão; lista, filtros e indicadores; categoria e unicidade;
- idempotência (repetição, conflito e chave concorrente); rollback de criação falha; atualizações concorrentes;
- matriz de papéis e unidade; isolamento entre organizações; mass assignment e tokens; Identity indisponível sem escrita;
- RLS direto e a corrida arquivar categoria × associar ingrediente.

## 9. E2E real

Ambiente:
- Keycloak, gateway (sessão BFF, CSRF e TokenRelay), identity-service e operations-service sobre o PostgreSQL local com RLS;
- Vite na 5174 (a 5173 estava ocupada por um Vite de outra ferramenta, não tocado);
- sem fixtures no frontend.

O ensaio rodou duas vezes, 1/1 em cada (sufixos `MX85C3S0` e `MX85EUZG`); a segunda incluiu Identity parado.

Fluxo do OWNER `brasea.dev` (Casa Aurora Editada):
1. Login no Keycloak e entrada em Ingredientes pelo cabeçalho.
2. Command Palette lista "Categorias de ingrediente".
3. Cria a categoria, que persiste depois do reload.
4. Cria um ingrediente pela interface: MASS oferece só mg, g e kg; ao trocar para VOLUME, a unidade volta para mL e as opções passam a mL e L; escolhe L. GET direto retorna ETag "0".
5. Cria um segundo ingrediente pela API. A repetição com a mesma chave devolve o mesmo id com `Idempotent-Replayed: true`; a mesma chave com outro corpo dá 409 `IDEMPOTENCY_CONFLICT`.
6. MASS+L: 400 `INCOMPATIBLE_UNIT`. PATCH g em ingrediente de volume: 409 `MEASUREMENT_DIMENSION_IMMUTABLE`. PATCH sem If-Match: 428.
7. Indicadores conferidos com `/ingredients/summary`.
8. Busca por código; filtros de dimensão e unidade; filtro de categoria; ordenação nos dois sentidos; cards e tabela.
9. Edição de L para mL com a dimensão somente leitura; PATCH com versão antiga: 412.
10. Arquiva com confirmação, filtra arquivados e reativa.
11. Categoria em uso: 409 `INGREDIENT_CATEGORY_IN_USE`, e a interface mostra a explicação.
12. Tema escuro, axe e 8 viewports sem rolagem horizontal.
13. O foco volta ao botão depois do modal; estado vazio real.
14. Versão final ETag "3".

Papéis:
- `brasea.gestor` (MANAGER): lê com a unidade do contexto, sem botões de gestão; POST e PATCH diretos dão 403.
- `brasea.caixa` e `brasea.kitchen`: sem link de Ingredientes, "Acesso indisponível", nenhuma tabela, GET direto 403.

Revogação: o proprietário suspende o gestor; a chamada seguinte, com a sessão aberta, dá 403 e a interface sai dos dados. Depois de reativado, volta a 200.

Isolamento (`brasea.isolada`, Casa Isolada):
- lista da organização A: 403;
- ingrediente de A pelo id na própria organização: 404;
- busca pelo código de A: 0 resultados;
- categoria de A em criação própria: 404 `INGREDIENT_CATEGORY_NOT_FOUND`;
- PATCH cruzado: 404;
- POST sem CSRF: 403.

Identity parado: 503 `IDENTITY_UNAVAILABLE`, e a interface mostra "Contexto indisponível" sem tabela. Reiniciei o Identity fora do teste e a readiness voltou 200.

Auditoria no banco (`auditoria-banco.txt`, ensaio `MX85C3S0`):

| Ação | Linhas |
|---|---|
| INGREDIENT_CREATED | 2 (a repetição idempotente não gerou linha) |
| INGREDIENT_UPDATED | 1 |
| INGREDIENT_ARCHIVED | 1 |
| INGREDIENT_REACTIVATED | 1 |
| INGREDIENT_CATEGORY_CREATED | 1 |

Todas as linhas têm ator e correlation id. As escritas recusadas gravaram 0 linhas.

## 10. Evidências

`docs/engineering/evidence/BRASEA-ENG-015/` traz 33 capturas reais e `auditoria-banco.txt`. As capturas são da segunda execução, exceto quando o nome indica outra coisa:
- ingredientes: inicial, tabela e cards (claro e escuro), indicadores, pesquisa, filtros, ordenação, arquivados, estado vazio;
- modais: novo ingrediente (claro e escuro), edição, categoria; confirmação de arquivamento; categoria em uso;
- categorias de ingrediente (claro e escuro); Command Palette;
- gestor somente leitura e revogado; caixa e cozinha sem ingredientes; Identity indisponível;
- 8 viewports: 1920, 1440, 1366, 1024, 768, 390, 375 e 320.

Todas as capturas usam `capture()`, que espera o fim das animações.

## 11. Creative QA e acessibilidade

- O axe não acusou violações em:
  - modal de categoria; modal de ingrediente (claro e escuro); confirmação;
  - categorias (claro e escuro); filtros; tabela e cards (claro e escuro);
  - visão do gestor.
- Ember Editorial preservado (Poppins, paleta, superfícies e bordas do DS); o rótulo flutuante da busca não colide mais com o ícone.
- Em 320–390 px a página não rola horizontalmente; a tabela rola dentro do próprio cartão, como no catálogo da ENG-014.
- Isso não declara conformidade WCAG 2.2 AA integral: falta teste manual com leitor de tela e outros navegadores.

## 12. Quality Gate (03/12/2026, sequencial, exit codes)

| Comando | Resultado |
|---|---|
| operations `.\mvnw.cmd -B verify` | 0 — 91 testes, 306 s |
| identity `.\mvnw.cmd -B verify` | 0 — 35 testes, 149 s |
| gateway `.\mvnw.cmd -B verify` | 0 — 23 (1 ignorado), 66 s |
| `pnpm typecheck` | 0 |
| `pnpm lint` | 0 |
| `pnpm format:check` | 1 nesta cópia de trabalho, só por fim de linha CRLF (seção 13). Conteúdo versionado: 0 (`prettier --check .` num worktree LF do HEAD) |
| `pnpm tokens:check` | 0 |
| `pnpm openapi:lint` | 0 — 19 avisos, 0 erros |
| `pnpm exec vitest run --maxWorkers=1` | 1 (212/213, timeout de 5 s) → corrigido (`5236622`) → 0, 213/213 |
| `pnpm exec playwright test --workers=1` (`BRASEA_E2E_PORT=4174`) | 0 — 66/66 |
| `pnpm build` | 0 — entrada `index` 380,64 kB (120,77 kB gzip; ENG-014: 379,64 kB); CSS 80,98 kB |
| `pnpm build-storybook` | 0 |
| `scripts/verify-foundation.ps1` | 0 — REQUIRED: PASS |
| E2E ao vivo (`playwright.live.config.ts`) | 0 — 1/1, duas execuções |
| Varredura de segredos no diff | nenhum segredo; senhas só por variável de ambiente lida de `infra/compose/.env`, que não é versionado |

Chunks lazy novos: `IngredientsPage` 12,61 kB, `IngredientCategoriesPage` 7,46 kB e `IngredientParts` 11,93 kB. Nenhum teste foi ignorado além do `GatewayIdentityLiveIT`, que já era ignorado.

## 13. Falhas e correções durante a missão

- **Vitest:** `management.test.tsx` ("cria produto com Idempotency-Key…", da ENG-014) passou de 5 s na suíte completa com um worker (5054 ms). Já tinha falhado assim numa execução anterior desta missão; numa repetição isolada, a máquina suspensa levou o tempo de alguns testes a centenas de segundos, e uma nova repetição passou 12/12 em 11,8 s. Correção: orçamento de 20 s, igual ao do teste de criação de ingrediente (`5236622`); a suíte completa então deu 213/213.
- **`format:check`:**
  - O Git do sistema tem `core.autocrlf=true`, e a cópia de trabalho de 02/12 está em CRLF, enquanto o índice está em LF (`git ls-files --eol`: 547 arquivos `i/lf w/crlf`).
  - Seis arquivos meus tinham problema real de formatação ou EOL misto; foram corrigidos em `a10f68b`.
  - Depois disso, `prettier --check . --end-of-line auto` dá 0 nesta cópia, e `prettier --check .` num worktree temporário com LF dá 0. O worktree foi removido.
  - Não alterei a configuração Git nem reescrevi a cópia de trabalho da proprietária.
- **`IngredientIT`:**
  - Depois de uma instrução recusada no bloco RLS de `catalog.manage`, o teste fazia rollback sem reassociar o contexto; passou a fazer as duas coisas.
  - A busca com `%` era codificada duas vezes pelo RestClient; passou a enviar `100%` cru.
- **`isUnit('toString')`:** retornava verdadeiro pela cadeia de protótipo; trocado por `Object.hasOwn` (bug real apontado por teste).
- **`watch()` do React Hook Form:** gerava aviso do React Compiler; trocado por `useWatch` e `getValues`.
- **Mensagens de commit:** algumas foram gravadas com BOM no assunto. Foram reescritas localmente antes de qualquer push.
- **Suíte Playwright padrão:** a `creative-qa` regrava as capturas históricas de `BRASEA-ENG-002-R01`. Restaurei os arquivos com `git restore`; nada disso foi commitado.
- **Docker** (antes do backend): sockets AF_UNIX antigos. Renomeei `Docker\run` e `docker-secrets-engine` para `*.stale-eng015` (não apagados). Nenhum volume foi tocado.

## 14. Ambiente do ensaio e restauração

- `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\brasea-afunix`, só nos processos locais.
- Gateway com `BRASEA_GATEWAY_PUBLIC_BASE_URL=http://localhost:5174` e redirect 5174 por variável de ambiente.
- URIs 5174 (redirect, web origin e post-logout) acrescentadas temporariamente ao cliente `brasea-gateway` do Keycloak local, a partir de um backup da configuração original. **Restauradas** ao fim (estado conferido: só 5173), e o backup temporário foi apagado.
- identity, operations, gateway e Vite 5174 iniciados por mim foram parados. PostgreSQL, Keycloak e Mailpit (compose `brasea-local`) continuam no ar. Kafka não foi iniciado.
- Dados sintéticos `E2E … MX85C3S0` e `E2E … MX85EUZG` ficaram no banco local.

## 15. Estado Git

Base `647170d`. Commits:

```
37befcb feat(contracts): define ingredient management APIs
08f76ae feat(identity): add ingredient permissions to technical matrix 2026.12.03
8d83046 feat(ingredients): implement dimensional measurement model
265eef1 feat(ingredients): introduce ingredient domain
201edb2 refactor(operations): share authorized work and request fingerprint in foundation
abb5064 feat(ingredients): implement authorized ingredient lifecycle
99a21d3 feat(database): persist tenant scoped ingredients
29dc634 test(ingredients): cover lifecycle, tenancy, RLS and architecture
271372b feat(gateway): expose protected ingredient routes
43327ab fix(ui): keep the floating label clear of the leading icon
453787b style(contracts): format the ingredient summary schema
4eecedb fix(web): resolve the access gate when Identity is unavailable
1e98fb0 test(e2e): capture evidence only after animations settle
009252b refactor(management): share the HTTP client and section navigation
7442894 feat(management): add the ingredient and ingredient category experience
cf7c25e test(e2e): verify the live ingredient lifecycle, roles and isolation
a10f68b style(web): format the ingredient experience
5236622 test(web): give the product creation test room under the full suite
```

O commit de documentação (este relatório, `CURRENT_STATE.md`, `ROADMAP.md` e o README do operations) vem depois. A árvore fica limpa e nenhum arquivo não rastreado da proprietária foi tocado.

## 16. Limitações e decisões técnicas reversíveis

- Ingrediente por organização, sem variação por unidade. Leitura de MANAGER exige unidade atribuída.
- Quantidade existe só no domínio (`Quantity`); o cadastro guarda apenas a unidade base. O uso real fica para estoque e receitas (ENG-016/017).
- A repetição idempotente devolve o estado atual do recurso, não o corpo original. Não há expurgo de idempotência.
- Sem Kafka nem Outbox (DEC-057; ENG-022).
- A Command Palette lista as seções de Management só quando Management está disponível.
- CI remota não executada. Sem deploy.

## Matriz de critérios

| Critério | Resultado | Evidência |
|---|---|---|
| Preflight Git e branch a partir da base com ENG-014 | PASS | Branch sobre `647170d` |
| Versões da stack confirmadas, sem atualização de dependências | PASS | Seção 3 |
| Módulo `ingredients` hexagonal verificado por Modulith e ArchUnit | PASS | `OperationsArchitectureTest` 16/16 |
| Ingredient e IngredientCategory | PASS | `IngredientDomainTest`, `IngredientIT` |
| Medição MASS/VOLUME/COUNT, BigDecimal exato, sem float, dimensão imutável | PASS | `MeasurementTest` 7/7; E2E 400/409 |
| Permissões mínimas e matriz versionada `2026.12.03` | PASS | `08f76ae`; identity 35/35; E2E por papel |
| V3 com RLS ENABLE+FORCE e grants mínimos; V1/V2 intactas | PASS | `IngredientIT` (migrations, privilégios, RLS direto); diff das migrations |
| Idempotência, If-Match/ETag, 428/412 | PASS | `IngredientIT`; E2E (replay, 409, 428, 412) |
| Auditoria | PASS | `auditoria-banco.txt` |
| Contrato antes da implementação | PASS | `37befcb`; `openapi:lint` 0 erros |
| Rotas no gateway com CSRF e TokenRelay | PASS | `OperationsIngredientRouteTest`, `GatewayFoundationTest`, E2E sem CSRF 403 |
| UI de ingredientes e categorias, navegação e Command Palette | PASS | Vitest; E2E; capturas |
| Indicadores reais, busca, filtros, ordenação, tabela/cards, paginação, estados | PASS (paginação com várias páginas coberta só por Vitest) | Vitest; E2E |
| Formulários com Modal, RHF e Zod; dimensão restringe unidade; ConfirmDialog | PASS | Vitest; E2E |
| Ember Editorial, claro e escuro | PASS | Capturas claro e escuro |
| 18.1 SearchInput | PASS | `43327ab`; teste do DS; capturas |
| 18.2 estado com Identity fora | PASS | `4eecedb`; `identity-indisponivel.png` |
| 18.3 capturas depois das animações | PASS | `1e98fb0`; `settle()` em todas as capturas |
| E2E: OWNER, MANAGER, CASHIER/KITCHEN, isolamento, revogação, Identity fora, dimensão incompatível, auditoria no banco | PASS | Seção 9 |
| axe claro e escuro | PASS | Seção 11 |
| 8 viewports sem rolagem horizontal | PASS | `ingredientes-*-{1920…320}.png` |
| Quality Gate sequencial com exit codes | PASS com ressalva | Seção 12; `format:check` da cópia CRLF documentado |
| Keycloak temporário restaurado; volumes preservados | PASS | Seção 14 |
| Sem estoque, receitas, custos, fornecedores ou novo microsserviço | PASS | Escopo, seção 2 |
| CI remota | NOT APPLICABLE | Não executada; sem push autorizado |
| Push, merge, deploy | NOT APPLICABLE | Não autorizados nesta missão |
