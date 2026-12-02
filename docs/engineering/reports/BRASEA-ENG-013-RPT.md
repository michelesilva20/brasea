# BRASEA-ENG-013 — Operations Service Foundation

**Status:** concluída localmente  
**Data:** 30/11/2026  
**Branch:** `feat/eng-013-operations-foundation`  
**Commit-base:** `4f460a2` (ENG-012 docs; contém o código verificado `21fcebd`)  
**HEAD final:** tip de `feat/eng-013-operations-foundation` (ver `git log -1`)  
**Remote:** sem push; `origin/main` permanece `8ff0bd7`

## Commits

| Hash | Mensagem |
|---|---|
| `1b594be` | chore(operations): initialize independent Spring Boot service |
| `cbb4db3` | feat(identity): expose authenticated authorization decisions |
| `b48c604` | feat(gateway): expose protected operations foundation |
| `0db9715` | feat(contracts): define operations and internal authorization APIs |
| `f0d0d2a` | chore(ops): add operations auth provisioning and run scripts |
| `280d213` | fix(contracts): use OpenAPI 3.1 nullables for unitId |
| `1198a8e` | docs(engineering): register ENG-013 execution results |
| `cf3420e`+ | tip documental da missão |

## Matriz de compatibilidade

| Tecnologia | Versão efetiva | Evidência |
|---|---|---|
| Java | Temurin 25.0.4.1 | `java -version` |
| Spring Boot | 4.2.0 | `services/operations-service/pom.xml` |
| Spring Modulith | 2.2.0 | BOM oficial; `ApplicationModules.verify()` executado |
| Spring Security / Resource Server | via Boot 4.2.0 | Resource Server audience `brasea-operations` |
| Spring Data JPA / Flyway / PostgreSQL | Boot BOM / driver runtime | migration V1 + Testcontainers `postgres:18.7` |
| ArchUnit | 1.4.1 (direto); Modulith traz 1.5.1 no classpath de teste | testes ArchUnit + Modulith passaram |
| Maven Wrapper | 3.10.2 | `.\mvnw.cmd --version` |
| Keycloak | 26.8.2 | compose local |
| Testcontainers | 2.0.5 | log Surefire |

Spring Modulith 2.2.0 é compatível com Spring Boot 4.2.0. Foi usado para verificação modular; não há publicação distribuída de eventos, JDBC event registry nem Outbox.

## Arquitetura

- Serviço: `services/operations-service`, namespace `dev.emilabs.brasea.operations`
- Modelo servlet Spring MVC + JPA (sem WebFlux)
- Pacote `foundation` com domínio, aplicação, adapters e segurança
- Identity permanece autoridade empresarial; Operations não consulta o banco `brasea_identity`
- Sem produtos, estoque, receitas, cardápios ou pedidos

## Banco e roles

- Banco já provisionado: `brasea_operations`
- Schema: `operations` (Flyway V1)
- Roles: `operations_migrator`, `operations_app` — `nosuperuser`, `nobypassrls`, `nocreatedb`, `nocreaterole`
- Runtime sem DDL comprovado no Testcontainers
- Fixture `operations.rls_probe` apenas em teste; não é tabela de negócio permanente

## Audience e autenticação entre serviços

- Issuer: `http://localhost:8180/realms/brasea`
- Access token do usuário: audiências `brasea-identity` e `brasea-operations` via mapper adicional no cliente `brasea-gateway` (script `provision-operations-auth.ps1`, sem reset de senhas)
- Cliente confidencial `brasea-operations`: service account, secret em `.env`, escopo `authorization.decide`, audience `brasea-identity`
- Chamada interna: `Authorization` = token de serviço; `Brasea-Actor-Token` = access token do usuário; subject só do JWT do ator
- Token do gateway sozinho é recusado na rota interna
- Identity audience validation permanece

## Autorização empresarial

- Porta `BusinessAuthorizationPort` / `IdentityAuthorizationClient`
- Identity: `POST /api/v1/identity/internal/authorization` + `DecideBusinessAuthorization`
- Reusa memberships, unidades visíveis e catálogo `2026.11.30`
- Permissão da fundação: `catalog.read`
- Fail-closed: indisponibilidade → `IDENTITY_UNAVAILABLE` (503); timeout → `AUTHORIZATION_TIMEOUT` (504)
- Sem cache de autorização

## TenantContext e RLS

- Contexto imutável após decisão positiva: `profileId`, `organizationId`, `unitId` opcional, `permission`, correlation id
- GUCs transaction-local: `brasea.organization_id`, `brasea.profile_id`, `brasea.unit_id`, `brasea.permission`
- `set_config` não autentica
- RLS demonstrado com fixture e role `operations_app`; limpeza após commit/rollback comprovada
- Risco residual: processo comprometido com SQL como `operations_app` ainda pode definir GUCs

## Gateway

- Rota explícita `GET /api/v1/operations/context` com TokenRelay
- Destino `brasea.gateway.operations-base-url` restrito ao loopback
- API interna do Identity não é publicada
- Correlation id propagado; headers reservados continuam removidos

## Contratos

- `contracts/openapi/operations.v1.yaml`
- `contracts/openapi/identity-internal.v1.yaml`
- Extensão em `gateway.v1.yaml`
- `pnpm openapi:lint`: válido, 17 avisos, 0 erros (Redocly 2.14.0)

## Quality Gate (executado)

| Verificação | Resultado |
|---|---|
| Operations `.\mvnw.cmd -B verify` | 24 testes, 0 falhas, BUILD SUCCESS |
| Identity `.\mvnw.cmd -B verify` | 34 testes, 0 falhas, BUILD SUCCESS (inclui `InternalAuthorizationIT` 3/3) |
| Gateway `.\mvnw.cmd -B verify` | 18 testes, 0 falhas, 1 ignorado, BUILD SUCCESS |
| OpenAPI lint | exit 0, 17 warnings |
| Smoke quatro papéis | `scripts/smoke-operations-authorization.ps1` exit 0 |
| Fail-closed Identity down | HTTP 503 `IDENTITY_UNAVAILABLE` |
| Revogação com sessão ativa | before 200 → denied 403 → after 200 |
| Frontend Vitest/Playwright | não reexecutados (frontend intocado) |

## Smoke e papéis

- OWNER (`brasea.dev`): `catalog.read` autorizado na Casa Aurora Editada
- MANAGER (`brasea.gestor`): autorizado na Unidade Aurora Centro; recusado na Aurora Norte
- CASHIER / KITCHEN: recusados em `catalog.read`
- Organização alheia (Casa Isolada): 403
- Suspensão do MANAGER: próxima chamada Operations 403 sem novo login; reativação restaura 200
- Janela documentada: a decisão é lida no Identity no momento da chamada; não há atomicidade distribuída com escrita futura no Operations

## Critérios CA-001 … CA-070

| ID | Resultado | Nota |
|---|---|---|
| CA-001 | PASS | Branch criada |
| CA-002 | PASS | Base `4f460a2` preservada |
| CA-003 | PASS | Compose/portas preservados |
| CA-004 | PASS | Stack validada sem upgrade |
| CA-005 | PASS | Maven Wrapper independente |
| CA-006 | PASS | Operations em `127.0.0.1:8082` |
| CA-007 | PASS | Commits incrementais |
| CA-008 | PASS | Fronteiras Identity × Operations |
| CA-009 | PASS | Hexagonal no foundation |
| CA-010 | PASS | Pacote modular foundation |
| CA-011 | PASS | Modulith 2.2.0 verificado |
| CA-012 | PASS | Sem domínio fictício permanente |
| CA-013 | PASS | Sem acesso ao banco Identity |
| CA-014–CA-020 | PASS | Banco, schema, roles, Flyway, sem DDL/BYPASSRLS |
| CA-021–CA-026 | PASS | Resource Server + audience própria |
| CA-027–CA-029 | PASS | Serviço + ator verificáveis |
| CA-030–CA-034 | PASS | Permissões no Identity, deny-by-default, headers sem autoridade |
| CA-035 | PASS | Secrets só em `.env` |
| CA-036–CA-044 | PASS | TenantContext + RLS fixture |
| CA-045–CA-052 | PASS | Contrato interno, gateway, correlation, problem details, timeouts, health |
| CA-053–CA-060 | PASS | Testes, ArchUnit, Modulith, smoke, papéis, OpenAPI |
| CA-061 | PASS | Frontend preservado sem alteração |
| CA-062 | PASS | CI matrix inclui operations-service (não executada no GitHub) |
| CA-063–CA-070 | PASS | Scripts, docs, diff, sem push/merge/deploy, relatório, base para ENG-014 |

## Limitações

- Endpoint `/api/v1/operations/context` é diagnóstico transitório da fundação
- Management/POS/Kitchen/Bloom continuam sem módulo operacional
- Sem Kafka/Outbox (DEC-057 permanece para missão futura)
- CI remota não foi executada no GitHub
- Sem push, merge ou deploy

## Próxima missão

BRASEA-ENG-014 — Products & Categories.
