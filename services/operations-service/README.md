# operations-service

Fundação executável do núcleo operacional da BRASEA.

## Escopo desta fundação

- Resource Server com audiência `brasea-operations`
- Schema PostgreSQL `operations` no banco `brasea_operations`
- Roles `operations_migrator` e `operations_app`
- Consulta autenticada ao identity-service para autorização empresarial
- Tenant context transaction-local após decisão positiva
- Endpoint transitório `GET /api/v1/operations/context`

A fundação em si não inclui módulos de negócio; catálogo, ingredientes, estoque, fichas técnicas, custos e cardápio vieram nas missões ENG-014 a ENG-019. Pedidos ainda não existem.

## Catalog (ENG-014)

- Módulo `dev.emilabs.brasea.operations.catalog` (domain, application, adapter); casos de uso explícitos com `CatalogAccess` (decisão do Identity → transação → GUCs transaction-local).
- Rotas `/api/v1/operations/organizations/{organizationId}/products`, `/categories` e `/catalog/summary`, com `…/{id}/archive` e `…/{id}/reactivate`. Contrato: `contracts/openapi/catalog.v1.yaml`.
- Leitura `catalog.read`, escrita `catalog.manage`; papéis de unidade enviam `unitId` de uma unidade atribuída.
- Migration `V2__catalog_products_categories.sql`: RLS FORCE, grants por coluna sem DELETE, auditoria transacional, idempotência durável e gatilhos de categoria.
- Money em BRL (0,01–999.999,99, escala 2, sem arredondamento). SKU informado, único por organização.
- Relatório: `docs/engineering/reports/BRASEA-ENG-014-RPT.md`.

## Ingredients (ENG-015)

- Módulo `dev.emilabs.brasea.operations.ingredients` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}); a autorização e a impressão digital da requisição vêm de `foundation.application` (`AuthorizedWork`, `RequestFingerprint`), compartilhadas com o catálogo.
- Medição: `MeasurementDimension` (MASS, VOLUME, COUNT), `MeasurementUnit` (MG, G, KG, ML, L, UNIT) e `Quantity` em `BigDecimal` com conversão exata; dimensão imutável depois da criação.
- Rotas `/api/v1/operations/organizations/{organizationId}/ingredients`, `/ingredients/summary` e `/ingredient-categories`, com `…/{id}/archive` e `…/{id}/reactivate`. Contrato: `contracts/openapi/ingredients.v1.yaml`.
- Leitura `ingredients.read` (OWNER; MANAGER com unidade), escrita `ingredients.manage` (OWNER), introduzidas na matriz `2026.12.03` (hoje `2026.12.08`).
- Migration `V3__ingredients.sql`: RLS FORCE, grants mínimos sem DELETE, auditoria transacional e idempotência durável. Sem estoque, receitas, custos ou fornecedores.
- Relatório: `docs/engineering/reports/BRASEA-ENG-015-RPT.md`.

## Inventory (ENG-016)

- Módulo `dev.emilabs.brasea.operations.inventory` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}); reutiliza a medição de `ingredients` pela interface nomeada `measurement`.
- Saldo por organização + unidade + ingrediente. Toda chamada exige `unitId` (400 `UNIT_CONTEXT_REQUIRED` antes de consultar o Identity), inclusive para o OWNER.
- Movimentações RECEIPT, ADJUSTMENT_IN, ADJUSTMENT_OUT, LOSS, COUNT e REVERSAL num livro imutável (só SELECT e INSERT). Correção só por estorno, uma vez por movimentação. Contagem informa o total; o servidor grava a diferença sob bloqueio do saldo.
- Permissões: `inventory.read` para leitura; `inventory.manage` (OWNER) para entrada, ajustes e estorno; `inventory.count` (OWNER e MANAGER, matriz `2026.12.08`) para contagem e perda.
- Quantidade em texto decimal (até 12 inteiros e 6 casas), convertida sem arredondamento para a unidade canônica (G, ML, UNIT); saldo `NUMERIC(21,6)` nunca negativo; UNIT só inteiro. Ingrediente arquivado recusa entrada (409 `INGREDIENT_ARCHIVED`).
- Migration `V4__inventory.sql`: RLS FORCE por organização e unidade, grants mínimos e idempotência durável. Reserva preparada (sempre 0). Sem custo, lotes, validade, estoque mínimo, transferências ou datas retroativas.
- Rotas `…/inventory/balances`, `…/balances/{ingredientId}`, `…/summary`, `…/movements` e `…/movements/{movementId}/reverse`. Contrato: `contracts/openapi/inventory.v1.yaml`.
- Relatório: `docs/engineering/reports/BRASEA-ENG-016-RPT.md`.

## Recipes (ENG-017)

- Módulo `dev.emilabs.brasea.operations.recipes` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}); depende só da interface nomeada `measurement` de `ingredients`. Leituras de ingrediente e produto são SQL no próprio adapter, sob RLS; nenhum módulo depende de `recipes` (ArchUnit).
- Ficha técnica da organização (P1), com vínculo opcional a produto do catálogo e no máximo uma ficha ativa por produto (P2, índice único parcial).
- Rascunho editável (`PUT …/draft`, If-Match) e versões publicadas imutáveis e numeradas (`POST …/versions`, Idempotency-Key + If-Match). Publicar rascunho igual à versão atual: 409 `RECIPE_UNCHANGED`; sem rendimento ou sem itens: 409 `RECIPE_EMPTY`.
- Rendimento em porções (inteiro) ou unidade de medida (decimal exato) (P4). Itens em texto decimal convertidos sem arredondamento para G/ML/UNIT; UNIT só inteiro; ingrediente repetido recusado; ingrediente arquivado não entra em versão nova (P7). Passos de texto (P8). Sem fator de perda, sub-receita, custo ou consumo de estoque.
- Permissões (matriz `2026.12.09`): `recipes.read` para OWNER, MANAGER e KITCHEN; `recipes.manage` só OWNER (P9).
- Migration `V5__recipes.sql`: RLS ENABLE+FORCE em todas as tabelas, escrita exige `recipes.manage`; versões, itens e passos publicados só com SELECT e INSERT; DELETE apenas nas tabelas de rascunho; gatilhos de produto ativo e de ingrediente ativo e compatível; auditoria e idempotência. V1–V4 intactas.
- Rotas `…/recipes`, `…/recipes/summary`, `…/recipes/{id}`, `…/{id}/archive`, `…/{id}/restore`, `…/{id}/draft`, `…/{id}/versions` e `…/{id}/versions/{n}`. Contrato: `contracts/openapi/recipes.v1.yaml`.
- Relatório: `docs/engineering/reports/BRASEA-ENG-017-RPT.md`.

## Costing (ENG-018)

- Módulo `dev.emilabs.brasea.operations.costing`; depende só de `foundation` e da interface `measurement`. Lê fichas, ingredientes e produtos por SELECT; nenhum módulo depende dele (ArchUnit).
- Custo do ingrediente: valor em BRL (0 a 999999.99) por uma quantidade. Cada registro é uma entrada numerada e imutável; vale a última. Ingrediente arquivado não recebe custo novo (409 `INGREDIENT_ARCHIVED`).
- Custo da ficha: calculado na leitura, em fração exata, com os custos atuais. Com item sem custo, a cobertura é `INCOMPLETE` e nenhum valor da ficha é devolvido. Comparação com o preço só com produto e rendimento em porções ou unidades. Sem fator de correção nem custo indireto.
- Permissões (matriz `2026.12.10`): `costs.read` para OWNER e MANAGER; `costs.manage` só OWNER.
- Migration `V6__ingredient_costs.sql`: RLS ENABLE+FORCE; a leitura também exige permissão de custo no contexto; o livro aceita só SELECT e INSERT. V1–V5 intactas.
- Rotas `…/ingredient-costs`, `…/ingredient-costs/summary`, `…/ingredient-costs/{ingredientId}/entries`, `…/recipe-costs` e `…/recipe-costs/{recipeId}`. Contrato: `contracts/openapi/costs.v1.yaml`.
- Relatório: `docs/engineering/reports/BRASEA-ENG-018-RPT.md`.
- ENG-019: `…/menu-item-costs?unitId=` compara o custo por porção da ficha publicada com o preço efetivo de cada item do cardápio da unidade (status `COMPLETE`, `INCOMPLETE`, `NO_RECIPE` ou `NOT_PORTIONED`).

## Menu (ENG-019)

- Módulo `dev.emilabs.brasea.operations.menu` (domain, application/{port,usecase}, adapter/{in/web,out/persistence}); usa o `Money` do catálogo pela interface nomeada `money` e lê produtos, categorias e fichas por SELECT, sob RLS.
- Um cardápio por unidade (P1). Seções são as categorias do catálogo; a unidade só define a ordem (P2). Produto sem ficha técnica entra com aviso `hasRecipe=false` (P4).
- Preço efetivo calculado no servidor: o preço da unidade quando existe, senão o do catálogo (P3), em decimal exato (0,01 a 999999,99). Sem rascunho nem publicação: cada mudança vale na hora (P6).
- Disponibilidade manual por item e unidade, com motivo opcional de até 120 caracteres (P5). Produto ou categoria arquivados somem das leituras e voltam com o preço e a ordem que tinham quando restaurados (P9).
- Permissões (matriz `2026.12.11`): `menu.read` (OWNER e MANAGER), `menu.availability` (OWNER e MANAGER) para pausar e retomar, `menu.manage` (só OWNER) para incluir, retirar, mudar preço e ordenar (P8).
- Migration `V7__menu.sql`: `menus`, `menu_sections`, `menu_items`, `menu_audit` e `menu_idempotency`, com RLS ENABLE+FORCE por organização e unidade, grants por coluna sem DELETE, retirada lógica e gatilhos de produto ativo e de alteração permitida a `menu.availability`. V1–V6 intactas.
- Rotas `…/units/{unitId}/menu`, `…/menu/summary`, `…/menu/candidates`, `…/menu/items`, `…/menu/items/{itemId}` (PATCH com If-Match), `…/pause`, `…/resume`, `…/remove`, `…/menu/order` (PUT com If-Match) e `…/menu-placements`. Contrato: `contracts/openapi/menu.v1.yaml`.
- Relatório: `docs/engineering/reports/BRASEA-ENG-019-RPT.md`.

## Stack

- Java 25
- Spring Boot 4.2.0
- Spring Modulith 2.2.0 (verificação modular; sem publicação distribuída de eventos)
- Spring Security OAuth2 Resource Server
- Spring Data JPA + Flyway + PostgreSQL
- ArchUnit 1.5.1 (versão única, a mesma do Spring Modulith)
- Testcontainers

## Porta local

`127.0.0.1:8082`

## Ordem de inicialização

1. Compose (`brasea-local`): PostgreSQL, Keycloak
2. `scripts/provision-operations-auth.ps1` (não altera senhas de usuários)
3. `scripts/run-identity.ps1`
4. `scripts/run-operations.ps1`
5. `scripts/run-gateway.ps1`

## Verificação

```powershell
scripts/verify-operations.ps1
```

## Modelo de confiança

- Identidade do usuário: access token com audiência `brasea-operations`
- Autorização empresarial: identity-service, via cliente `brasea-operations` + `Brasea-Actor-Token`
- `set_config` não autentica; RLS é defesa em profundidade
- Indisponibilidade do Identity é fail-closed
