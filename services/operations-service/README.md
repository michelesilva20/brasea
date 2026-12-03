# operations-service

Fundação executável do núcleo operacional da BRASEA.

## Escopo desta fundação

- Resource Server com audiência `brasea-operations`
- Schema PostgreSQL `operations` no banco `brasea_operations`
- Roles `operations_migrator` e `operations_app`
- Consulta autenticada ao identity-service para autorização empresarial
- Tenant context transaction-local após decisão positiva
- Endpoint transitório `GET /api/v1/operations/context`

Não inclui ingredientes, estoque, receitas, cardápios ou pedidos.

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
- Leitura `ingredients.read` (OWNER; MANAGER com unidade), escrita `ingredients.manage` (OWNER), matriz `2026.12.03`.
- Migration `V3__ingredients.sql`: RLS FORCE, grants mínimos sem DELETE, auditoria transacional e idempotência durável. Sem estoque, receitas, custos ou fornecedores.
- Relatório: `docs/engineering/reports/BRASEA-ENG-015-RPT.md`.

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
