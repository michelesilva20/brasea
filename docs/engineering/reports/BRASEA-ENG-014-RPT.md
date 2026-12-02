# BRASEA-ENG-014 — Products & Categories

## 1. Status

Concluída localmente em 01–02/12/2026. Catálogo de produtos e categorias funcional de ponta a ponta: domínio, PostgreSQL com RLS real, autorização no Identity, idempotência, optimistic locking, auditoria, contrato OpenAPI, gateway, Management autenticado com Produtos e Categorias, testes reais e E2E ao vivo. Pendências e limites honestos na seção 30.

## 2. Branch

`feat/eng-014-products-categories`

## 3. Commit-base

`4058321` (tip de `feat/eng-013-operations-foundation`). O `4f460a2` informado na missão é o commit-base da ENG-013 (docs da ENG-012) e **não** contém o código da ENG-013; por isso a branch saiu de `4058321`, que contém todas as entregas da ENG-013. `origin/main` (`8ff0bd7`) é ancestral e não foi usado.

## 4. HEAD final

Ver `git log -1` na branch (o commit documental fecha a sequência abaixo).

## 5. Commits

| Hash | Mensagem |
|---|---|
| `6214532` | feat(catalog): introduce product and category aggregates with money and SKU |
| `6b39fd9` | feat(database): persist tenant scoped catalog with real RLS |
| `5469f36` | feat(catalog): implement product and category lifecycle with authorization |
| `d34ece1` | test(catalog): verify persistence, RLS, concurrency and cross-tenant isolation |
| `783dd88` | feat(gateway): expose protected catalog routes and strip actor token |
| `51eeffc` | feat(contracts): define product and category APIs |
| `2803c53` | feat(management): enable authenticated catalog experience |
| `5b21077` | feat(web): implement product and category management interface |
| `49c855f` | fix(gateway): accept the configured public origin in CORS |
| `2614713` | fix(ui): refine catalog accessibility and unit context |
| `1192edc` | test(e2e): verify authenticated product lifecycle and tenant isolation |
| `693beb9` | chore(operations): apply prettier to test profile |
| (tip) | docs(engineering): register ENG-014 execution results |

## 6. Modelo de domínio

- `ProductCategory` (aggregate root): id, organizationId, `CategoryName` (2–80, NFC, espaços colapsados, chave minúscula única por organização), descrição opcional (≤ 500), status ACTIVE/ARCHIVED, datas, versão. Sem hierarquia.
- `Product` (aggregate root): id, organizationId, categoryId, `ProductName` (2–120), descrição opcional, `ProductSku`, `Money` (preço base de catálogo), status, datas, versão. Sem custo, margem, estoque, receita, variantes ou preço de cardápio.
- `CatalogStatus` comum (ACTIVE/ARCHIVED). `ProductId`/`CategoryId` não viraram value objects: não têm comportamento além do UUID.
- Atualização sem efeito não altera versão nem gera auditoria. organizationId não tem mutador.
- Arquivar categoria com produto ativo → `CATEGORY_IN_USE`. Categoria arquivada não recebe produto novo, movido ou reativado → `CATEGORY_ARCHIVED`. Nada é arquivado ou excluído em cascata.

## 7. Arquitetura modular

`dev.emilabs.brasea.operations.catalog` com `domain/{product,category,shared}`, `application/{port,usecase}` e `adapter/{in/web,out/persistence}`. Treze casos de uso explícitos (os doze pedidos + `GetCatalogSummary`), sem serviço CRUD genérico. `CatalogAccess` aplica a ordem: decisão do Identity (fora da transação, sem cache) → conferência de organização, unidade e permissão → transação local → GUCs transaction-local → trabalho → commit/rollback. A fundação publica named interfaces (`domain`, `application`, `web`, `security`) via `package-info`. `ApplicationModules.verify()` passa com dois módulos (`foundation`, `catalog`). ArchUnit: domínio sem Spring/JPA/JDBC, adaptadores web sem persistência, aplicação sem adaptadores, fundação sem dependência do catálogo.

ArchUnit: a ENG-013 tinha `archunit-junit5` 1.4.1 (direto) e `archunit` 1.5.1 (via Modulith). Os testes usam só a API programática; o engine JUnit 5 não era usado. Substituído por `com.tngtech.archunit:archunit:1.5.1` (test). Versão única resolvida: **1.5.1** (`mvnw dependency:tree`).

## 8. Migrations

`V2__catalog_products_categories.sql` (V1 intacta). Aplicada em Testcontainers (migração limpa e upgrade V1→V2 em banco novo) e no volume local real (`flyway_schema_history`: 1 e 2, sucesso).

## 9. Modelo de dados

- `operations.product_categories` — PK, `unique (id, organization_id)`, `unique (organization_id, name_key)`, checks de status, nome, descrição, versão e datas; índice `(organization_id, status, name_key)`.
- `operations.products` — FK composta `(category_id, organization_id) → product_categories (id, organization_id)` (categoria de outro tenant é impossível), `unique (organization_id, sku)`, checks de SKU, preço (0,01–999.999,99), moeda (`BRL`), status, versão e datas; índices `(organization_id, lower(name))`, `(organization_id, category_id, status)`, `(organization_id, status, updated_at desc, id)`.
- `operations.catalog_audit` — ator, organização, entidade, ação, campos alterados (`text[]`), correlation id, instante.
- `operations.catalog_idempotency` — PK `(organization_id, actor_profile_id, operation, idempotency_key)`, hash, recurso, status.
- Gatilhos (SECURITY INVOKER, respeitam RLS): `products_category_guard` (FOR SHARE na categoria; recusa categoria arquivada) e `product_categories_archive_guard` (recusa arquivar com produto ativo). Fecham a corrida entre arquivar e associar.
- Listagem com JOIN único (sem N+1); totais por `count(*)` no banco; contagem de produtos ativos por subconsulta indexada na página.

## 10. RLS

ENABLE + FORCE nas quatro tabelas. Leitura: `organization_id = brasea.organization_id`. Escrita (INSERT/UPDATE): mesma organização **e** `brasea.permission = 'catalog.manage'`; auditoria e idempotência também exigem `actor_profile_id = brasea.profile_id`. Sem contexto: zero linhas e INSERT recusado. Contexto inválido (`not-a-uuid`): erro `22P02` (fail-closed). `operations_app`: SELECT/INSERT, UPDATE só em colunas mutáveis (id, organization_id e created_at fora), sem DELETE/TRUNCATE, sem UPDATE na auditoria, sem SUPERUSER e sem BYPASSRLS. Tabelas pertencem a `operations_migrator`. Testado diretamente com conexões `operations_app` (CatalogIT `rlsIsolatesRealCatalogTablesForTheRuntimeRole`): org A × B, ausência de contexto, contexto inválido, INSERT/UPDATE indevido, alteração de organization_id (`42501`), DELETE (`42501`), categoria de outro tenant (`P0001`/`23503`), reutilização da conexão após commit e após rollback (0 linhas).

Risco residual (inalterado desde ENG-010/013): GUCs não autenticam; um processo comprometido que execute SQL como `operations_app` pode definir o próprio contexto. RLS é defesa em profundidade.

## 11. Autorização

Permissões efetivas: `catalog.read`, `catalog.manage` (matriz `2026.11.30`, sem alteração no Identity). OWNER lê e gerencia; MANAGER lê **somente com uma unidade atribuída** no contexto (o Identity exige unidade para escopo UNIT) e não escreve; CASHIER e KITCHEN sem acesso. Fronteira organização × unidade: o catálogo é da organização; a unidade é apenas o contexto que autoriza a leitura de um papel subordinado. Nenhuma permissão foi ampliada. Cada chamada consulta a decisão vigente; não há cache.

## 12. Segurança entre serviços

Mantidos: audiência `brasea-operations` no Resource Server, cliente de serviço `brasea-operations` com escopo `authorization.decide` e audiência `brasea-identity`, ator por `Brasea-Actor-Token`. Novo: o gateway remove `Brasea-Actor-Token` (e `Cookie`) de requisições externas — teste em `GatewayFoundationTest` comprova que o upstream não recebe nenhum dos dois. O operations-service ignora o cabeçalho vindo do cliente (CatalogIT e E2E: cabeçalho forjado → 403). O token não aparece em logs nem em respostas (Problem Details só com mensagem e código).

## 13. Money (proposta técnica)

`BigDecimal` + moeda. Moeda autorizada: BRL (Brazil First; a moeda da organização mora no Identity e não chega na decisão — proposta restritiva e reversível). Escala ≤ 2, normalizada para 2 sem perda; mais casas são recusadas, nunca arredondadas. Intervalo 0,01–999.999,99: **preço zero recusado** (proposta restritiva). Contrato textual (`"42.90"`); número JSON é recusado. Frontend converte "1.234,5" → `"1234.50"` por dígitos, sem float.

## 14. SKU (proposta técnica)

Informado pela pessoa (sem Product Bible/PRD recuperados não há regra de geração; nada de contador em memória). Normalização: trim + maiúsculas. 1–32 caracteres `A–Z 0–9 . _ -`, começando e terminando em letra/número. Único por organização (`products_sku_unique`); igual em outra organização é permitido (testado). Não é prova de autorização.

## 15. Idempotência

`Idempotency-Key` obrigatória (16–80 `[A-Za-z0-9_-]`) em criação de produto e categoria. Escopo organização + ator + operação. Hash SHA-256 canônico dos campos já normalizados. A chave é reivindicada na mesma transação; falha faz rollback da reivindicação (testado: conflito de SKU não deixa registro e a mesma chave funciona depois). Mesma chave + mesmo conteúdo → 201 com `Idempotent-Replayed: true` e o mesmo id; conteúdo diferente → 409 `IDEMPOTENCY_CONFLICT`. Quatro requisições concorrentes com a mesma chave criam exatamente um produto. A autorização é refeita antes da repetição: vínculo suspenso recebe 403. A repetição devolve a representação atual do recurso criado (não guarda payload). Retenção: indefinida nesta missão; expurgo é trabalho futuro.

## 16. Auditoria

`PRODUCT_CREATED/UPDATED/ARCHIVED/REACTIVATED` e `CATEGORY_*`, na mesma transação, com ator, organização, entidade, ação, campos alterados, correlation id e instante. Sem tokens nem payload. Sem auditoria para alteração sem efeito. Verificado no banco local após o E2E: produto `b7baf134-…` com `PRODUCT_CREATED (name,sku,categoryId,basePrice,status)`, `PRODUCT_UPDATED (basePrice)`, `PRODUCT_ARCHIVED (status)`, `PRODUCT_REACTIVATED (status)`, todos com correlation id; versão final 3, preço 52.30.

## 17. Contratos

`contracts/openapi/catalog.v1.yaml` (OpenAPI 3.1), incluído em `pnpm openapi:lint`. Operation ids, schemas, segurança, paginação (padrão 20, máximo 100, tela usa 12), filtros, lista fechada de ordenação (desempate por id), Idempotency-Key, If-Match/ETag, códigos Problem Details, correlation id. Lint: válido, **18 avisos** (17 anteriores + `info-license` do novo arquivo; licença não foi inventada). Os 5 avisos novos da ENG-013: `info-license` em `operations.v1` e `identity-internal.v1` (2) e `operation-4xx-response` nos três endpoints de health do operations (3). Ambos legítimos: licença não definida pela proprietária; health não tem resposta 4xx real. Não foram silenciados.

## 18. Gateway

`OperationsCatalogRoute`: GET em lista/item/summary, POST em criação/arquivar/reativar, PATCH em item; tudo com TokenRelay; sem curinga `**`. CSRF continua obrigatório (POST/PATCH sem token → 403, sem chegar ao upstream). CORS: `If-Match`/`Idempotency-Key` permitidos, `ETag` exposto. Correção: as origens CORS agora incluem a origem de `brasea.gateway.public-base-url` (sem curingas) — antes, um frontend local em outra porta recebia 403 vazio.

## 19. Management

`management` fica AVAILABLE só com `management.access` **e** `catalog.read` (destino funcional `/app/management/products`); sem `catalog.read` continua "Ainda não disponível". Estoque, pedidos, financeiro e analytics não foram ativados. Link "Catálogo" na barra autenticada. Troca de organização/unidade remonta as páginas (filtros e dados descartados). `/preview/*` intocado.

## 20. Produtos

`/app/management/products`: breadcrumb, cabeçalho, ação Novo produto (só com `catalog.manage`), link para categorias, indicadores reais (total, ativos, categorias ativas, do endpoint de resumo), toolbar (busca com debounce, categoria, status, ordenação, tabela/cards, limpar), DataTable, cards com placeholder autoral (pétala oficial do Bloom + iniciais; sem fotos, upload ou base64 — imagens ficam para quando houver infraestrutura de mídia homologada), paginação, loading/empty/error, modal RHF+Zod com Idempotency-Key estável por conteúdo, If-Match, tratamento de 409/412/428, ConfirmDialog de arquivamento sem linguagem de exclusão, toasts só após a API.

## 21. Categorias

`/app/management/categories`: busca, status, cards com contagem real de produtos ativos, criação, edição, arquivar (explica "em uso" localmente e o servidor recusa com `CATEGORY_IN_USE`), reativar.

## 22. Design System

Reutilizados: PageContainer, PageHeader, Breadcrumb, MetricCard, Card, DataTable, FilterBar, SearchInput, Select, SegmentedControl, Badge, Modal, ConfirmDialog, ToastProvider, Skeleton, EmptyState, ErrorState, Pagination, MotionReveal. Nenhuma primitive nova; sem Radix. Correção no DS: `Modal` e `Drawer` usavam `<header>`/`<footer>` dentro do diálogo, o que o axe acusava como landmark duplicado; viraram `<div>` com as mesmas classes. Stories: `Plataforma/Management/Catálogo` (card, card arquivado, status e preço, arte, categorias, toolbar) com fixtures explicitamente demonstrativas.

## 23. Testes

| Suíte | Resultado |
|---|---|
| Domínio (`CatalogDomainTest`, sem Spring) | 10/10 |
| `CatalogIT` (Testcontainers `postgres:18.7`, runtime `operations_app`) | 15/15 |
| `OperationsArchitectureTest` (ArchUnit 1.5.1 + Modulith) | 10/10 |
| Operations total (`mvnw -B verify`) | 53/53, BUILD SUCCESS |
| Identity (`mvnw -B verify`, regressão) | 34/34, BUILD SUCCESS |
| Gateway (`mvnw -B verify`) | 21 executados, 1 ignorado (`GatewayIdentityLiveIT`), BUILD SUCCESS |
| Vitest (`--maxWorkers=1`) | 188/188 (23 arquivos) |
| Playwright (`--workers=1`, porta 4174) | 66/66 |
| E2E ao vivo `catalog-live.spec.ts` | 1/1 em 57 s |

CatalogIT cobre: migrations/privilégios, upgrade V1→V2, ciclo completo com auditoria e versões, paginação/busca (incl. `%` e `_` literais)/filtros/ordenação recusando colunas arbitrárias, unicidade de SKU e nome por tenant, categoria em uso/arquivada, idempotência (repetição, conflito, chave ausente, suspenso, outro tenant), rollback da reivindicação, idempotência concorrente, atualizações concorrentes (1×200, 3×412), matriz de papéis e unidade, isolamento entre organizações, mass assignment/JSON malformado/número no preço/token com audiência errada/cabeçalhos forjados, Identity indisponível sem escrita, RLS direto e a corrida arquivar × associar nos dois sentidos.

## 24. Falhas

- Docker Desktop parado; ao iniciar, travou em sockets AF_UNIX antigos (`Docker\run\dockerInference`, `docker-secrets-engine\engine.sock`) que o Windows não deixava apagar (erro 1920).
- Na mesma máquina, AF_UNIX falha dentro da pasta Temp do usuário, o que quebrava o `Selector` do Java (Tomcat não subia nos testes).
- Porta 5173 ocupada por outro projeto local (Vite do `maison`).
- Primeiras execuções do E2E: CORS recusando a origem 5174; axe acusando landmarks duplicados no modal, ordem de títulos nos cards de categoria e contraste lido no meio da animação; gestor sem unidade (o Identity não lista unidades para papéis subordinados); asserção de UI com Identity parado; reinício do Identity a partir do próprio teste não funcionou.
- `pnpm format:check` falhou em `application-test.yml` (arquivo da ENG-013, aspas).

## 25. Correções

- Pastas `Docker\run` e `docker-secrets-engine` renomeadas para `*.stale-eng014` (não apagadas). Nenhum volume tocado; "Reset to factory defaults" não foi usado.
- `JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:\tmp\brasea-afunix` só na sessão local (não versionado).
- Vite da BRASEA na 5174; gateway com `BRASEA_GATEWAY_PUBLIC_BASE_URL` e redirect 5174 por variável de ambiente; URIs 5174 adicionadas temporariamente ao cliente `brasea-gateway` do Keycloak local e **removidas** ao final (estado conferido: só 5173).
- CORS derivado da public-base-url; Modal/Drawer sem landmarks; h2 nos cards; unidade vinda de `access.unitIds`; axe espera animações (`Promise.allSettled`); asserção de Identity parado passou a exigir ausência de dados (sem tabela); retorno do Identity verificado fora do teste (GET de categorias 200 após subir de novo).
- Prettier aplicado ao `application-test.yml`.

## 26. E2E real

OWNER `brasea.dev` na Casa Aurora Editada: login Keycloak → Workspace com Management disponível → Categorias → cria categoria sintética (persistida após reload) → Produtos → cria produto → GET direto (ETag "0") → busca por nome e SKU → filtro de categoria → tabela/cards → edita preço 45,90→52,30 → reload confirma → PATCH com versão antiga 412 → arquiva → filtro arquivados → reativa → arquivar categoria em uso 409 `CATEGORY_IN_USE` → tema escuro → 8 viewports sem rolagem horizontal → foco volta ao botão após fechar modal → estado vazio → logout → novo login → produto persiste (ETag "3") → auditoria conferida no banco.
Papéis: `brasea.gestor` lê com unidade, sem botões, POST/PATCH diretos 403; `brasea.caixa` e `brasea.kitchen`: "Acesso indisponível" e GET direto 403. Revogação: proprietário suspende o gestor → próxima chamada 403 com a sessão aberta → reativa → 200. Segunda organização (`brasea.isolada`, Casa Isolada): lista da org A 403, produto A por id 404, busca própria 0, categoria A em produto próprio 404 `CATEGORY_NOT_FOUND`, PATCH cruzado 404, `Brasea-Actor-Token` forjado 403, POST sem CSRF 403. Identity parado: 503 `IDENTITY_UNAVAILABLE`, interface sem dados.

## 27. Evidências

`docs/engineering/evidence/BRASEA-ENG-014/` — 28 capturas reais do ensaio: workspace com Management, modais de categoria, novo produto e edição, categorias claro/escuro, pesquisa, filtro, tabela e cards claro/escuro, arquivados, confirmação de arquivamento, estado vazio, gestor somente leitura, gestor revogado, caixa e cozinha sem catálogo, Identity indisponível e 8 viewports (1920, 1440, 1366, 1024, 768, 390, 375, 320). Dados sintéticos com sufixo do ensaio ficaram no banco local (categorias e produtos `E2E …`, além de duas categorias de sondagem `Probe …` criadas no diagnóstico de CORS).

## 28. Creative QA

Ember Editorial preservado (Poppins, paleta, canvases, superfícies e bordas do DS). Achados: (a) a captura `produtos-tabela-light.png` saiu durante a entrada das linhas (aparência esmaecida; é o quadro da animação, não a cor final — o axe roda depois das animações); (b) o ícone do `SearchInput` encosta no rótulo flutuante quando vazio — comportamento do componente do DS, não alterado nesta missão; (c) paginação e estado de erro não têm captura ao vivo (poucos produtos na organização; erro coberto por Vitest e pela captura de Identity indisponível). Axe sem violações em produtos (claro/escuro), cards (claro/escuro), categorias (claro/escuro), filtros, modais, confirmação e visão do gestor. Isso não declara conformidade WCAG integral.

## 29. Quality Gate (executado em 02/12/2026, exit codes)

| Comando | Resultado |
|---|---|
| operations `.\mvnw.cmd -B verify` | 0 — 53 testes, 54 s |
| identity `.\mvnw.cmd -B verify` | 0 — 34 testes, 56 s |
| gateway `.\mvnw.cmd -B verify` | 0 — 21 (1 ignorado), 31 s |
| `pnpm typecheck` | 0 |
| `pnpm lint` | 0 |
| `pnpm format:check` | 1 → corrigido → 0 |
| `pnpm tokens:check` | 0 |
| `pnpm openapi:lint` | 0 — 18 avisos, 0 erros |
| `pnpm exec vitest run --maxWorkers=1` | 0 — 188/188 |
| `pnpm exec playwright test --workers=1` (BRASEA_E2E_PORT=4174) | 0 — 66/66 |
| `pnpm build` | 0 — entrada `index` 379,64 kB (120,57 kB gzip; antes 374,41 kB); CSS 79,59 kB |
| `pnpm build-storybook` | 0 |
| `scripts/verify-foundation.ps1` | 0 — REQUIRED: PASS |
| E2E ao vivo | 0 — 1/1 |
| Varredura de segredos no diff | nenhum segredo (só senhas descartáveis de Testcontainers) |

Chunks novos (lazy): `ProductsPage` 11,13 kB, `CategoriesPage` 7,13 kB, `ManagementLayout` 0,36 kB e um chunk compartilhado de formulário (`useCatalog`, 130,95 kB, com React Hook Form e Zod) carregado só no Management. A entrada cresceu 5,23 kB (rotas e catálogo do workspace). O limite de aviso do Vite não foi alterado. Startup do operations-service local: alguns segundos (não medido com precisão). CI remota: não executada no GitHub.

## 30. Limitações

- Sem geração automática de SKU, sem imagens de produto, sem variantes/combos/preço por unidade, sem expurgo de idempotência.
- Moeda limitada a BRL e preço mínimo 0,01 (propostas técnicas reversíveis).
- A repetição idempotente devolve o estado atual do recurso, não o corpo original.
- Papéis subordinados continuam sem listar unidades no Identity (limitação anterior); o catálogo usa a unidade do contexto autorizado.
- Com o Identity parado, a interface fica em "Carregando o contexto autorizado" (fail-closed, sem dados), não numa mensagem específica.
- Ambiente desta máquina: AF_UNIX quebrado na pasta Temp e 5173 ocupada; ver seção 25.
- Sem Kafka/Outbox (DEC-057; ENG-022).
- Sem deploy. CI remota não executada.

## 31. Decisões técnicas (propostas reversíveis)

Catálogo por organização; leitura de papel UNIT exige unidade atribuída; BRL apenas; preço > 0; SKU informado; arquivar categoria em uso recusado; categoria arquivada não recebe produto; arquivamento/reativação por `POST …/archive|reactivate` com If-Match; status padrão de listagem ACTIVE; JDBC em vez de JPA para controle explícito de SQL, RLS e bloqueios; `CatalogStatus` único para produto e categoria.

## 32. Estado Git

Branch `feat/eng-014-products-categories` sobre `4058321`. Árvore limpa exceto o PNG gastronômico sem licença, mantido fora do Git. Merge em `main` e push foram pedidos pela proprietária durante a missão, condicionados ao quality gate; o resultado está registrado na conversa da missão.

## 33. Estado dos serviços

PostgreSQL, Keycloak e Mailpit no ar (compose `brasea-local`). Kafka não foi iniciado. identity, operations, gateway e Vite foram parados ao fim do ensaio. Keycloak local restaurado (só 5173).

## Critérios de aceitação

| ID | Resultado | Evidência |
|---|---|---|
| CA-001–002 | PASS | Branch sobre `4058321`; ENG-013 preservada |
| CA-003 | PASS | Compose e volumes preservados; Docker recuperado sem reset |
| CA-004 | PASS | 13 commits incrementais |
| CA-005 | PASS | Java 25.0.4.1, Boot 4.2.0, Modulith 2.2.0, ArchUnit 1.5.1, Testcontainers/Postgres 18.7 |
| CA-006–015 | PASS | Domínio, VOs, ciclos de vida, invariantes (10 testes), ArchUnit + Modulith |
| CA-016–020 | PASS | V2 incremental, V1 intacta, upgrade V1→V2, FK composta, unicidade por tenant |
| CA-021 | PASS | 428/412 em IT e E2E; 4 PATCH concorrentes → 1×200, 3×412 |
| CA-022 | PASS | Auditoria na transação (IT + banco local após E2E) |
| CA-023–025 | PASS | Idempotência durável, concorrente e rollback da reivindicação |
| CA-026–028 | PASS | Resource Server, audiência, decisão do Identity por chamada |
| CA-029–032 | PASS | IT (matriz) e E2E com os quatro usuários |
| CA-033–035 | PASS | IT e E2E com `brasea.isolada` |
| CA-036–040 | PASS | RLS direto com `operations_app`, sem contexto, transaction-local, conexão reutilizada |
| CA-041 | PASS | 503 `IDENTITY_UNAVAILABLE` sem escrita (IT e E2E com Identity parado) |
| CA-042 | PASS | Suspensão do gestor com sessão aberta → 403 → reativação → 200 |
| CA-043–045 | PASS | CSRF 403 sem upstream; TokenRelay ao vivo; actor token removido e ignorado |
| CA-046 | PASS | Campos fora da lista → 400 |
| CA-047–048 | PASS | `catalog.v1.yaml`, lint exit 0 (18 avisos) |
| CA-049–060 | PASS | IT 15/15 e E2E ao vivo |
| CA-061–064 | PASS | Management disponível; Produtos e Categorias no E2E |
| CA-065–069 | PASS | Tabela, cards, cadastro, edição, arquivamento no E2E |
| CA-070 | PASS | Paginação real no IT e no Vitest; sem captura ao vivo (poucos dados) |
| CA-071–075 | PASS | Busca, filtros, permissões, contexto e estados (E2E + Vitest) |
| CA-076 | PASS | `/preview/*` intocado; Playwright 66/66 |
| CA-077–083 | PASS | DS reutilizado, Modal compartilhado, claro/escuro, 8 viewports, MotionReveal |
| CA-084 | PASS | axe sem violações nas telas do catálogo (não é conformidade WCAG integral) |
| CA-085 | PASS com ressalvas | Ver seção 28 (captura em animação, ícone do SearchInput, sem captura de paginação) |
| CA-086–094 | PASS | Ver seção 29 |
| CA-095–096 | PASS | E2E ao vivo 1/1 |
| CA-097–099 | PASS | Build, Storybook, 28 capturas reais |
| CA-100–101 | PASS | CURRENT_STATE e ROADMAP atualizados |
| CA-102 | PASS | Varredura do diff sem segredos |
| CA-103–104 | Ver estado Git | Push e merge feitos somente após o quality gate, por pedido explícito da proprietária |
| CA-105 | PASS | Este relatório |

`AGENTS.md` não foi alterado nesta missão: a atualização do escopo foi bloqueada pela política de permissões do agente e fica para a proprietária.

## 34. Próxima missão

BRASEA-ENG-015 — Ingredient Management.
