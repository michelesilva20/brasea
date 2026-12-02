# BRASEA-ENG-007 — Relatório de execução

Status: concluída localmente, com publicação bloqueada. Data: 29/11/2026.

## Workspace e Git

- Workspace: `C:\projetos\brasea`.
- Branch de origem: `feat/eng-006-backend-foundation`.
- Commit-base: `a2af9c8`. Ele contém a ENG-006. A base não foi `origin/main` (`8ff0bd7`).
- Branch: `feat/eng-007-gateway-bff`.
- Remote: `https://github.com/michelesilva20/brasea.git`, privado. Sem push, merge ou deploy.

Commits desta missão, do mais antigo ao mais novo:

| Commit | Mensagem |
| --- | --- |
| `2aed2ea` | `fix(identity): separar as roles de migracao e de runtime` |
| `888bf7a` | `feat(gateway): estabelecer a entrada HTTP com negacao por padrao` |
| `d8a0357` | `feat(contracts): iniciar a fundacao contract-first do gateway` |
| `19b9b3d` | `feat(bff): encaminhar a API local pela mesma origem` |
| `e43ee79` | `fix(web): estabilizar o carregamento da tela de acesso` |
| `402c7cc` | `chore(scripts): automatizar a subida e a verificacao do gateway` |
| `0f8afec` | `ci(backend): verificar o gateway junto com o identity-service` |
| `50bd13d` | `style: formatar contratos e o workflow do backend` |
| `e2bd5b5` | `fix(web): precarregar o acesso antes da navegacao assincrona` |

Commit de documentação: `3cb1346`. O commit seguinte apenas registra este hash no relatório.

## Matriz de compatibilidade

Consulta em 29/11/2026 à documentação oficial do release train: Release Train Version 2026.0.0 e Supported Boot Version 4.2.0. Spring Cloud Gateway aparece nessa train como 5.1.0.

| Tecnologia | Versão | Compatibilidade | Fonte |
| --- | --- | --- | --- |
| Java | Temurin 25.0.4.1 | Já usada pelo identity-service | Runtime local |
| Spring Boot | 4.2.0 | Mantida. Sem downgrade | Parent dos dois serviços |
| Spring Cloud | 2026.0.0 | Train estável para Boot 4.2.0 | https://docs.spring.io/spring-cloud-release/reference/index.html |
| Spring Cloud Gateway | 5.1.0 | Versão da train para o gateway | A mesma página, projeto spring-cloud-gateway |
| Starter | `spring-cloud-starter-gateway-server-webflux` | Modelo reativo. O starter MVC não foi usado | POM do gateway |
| Maven Wrapper | 3.10.2 | `.\mvnw.cmd --version` no gateway | Distribuição já verificada na ENG-006 |

Spring AI ficou fora. Não há milestone, snapshot nem release candidate.

## Arquitetura do gateway

O serviço está em `services/gateway`, namespace `dev.emilabs.brasea.gateway`. O build é independente e não tem dependência Java do identity-service. Não acessa banco.

O processo é WebFlux. Não foi adicionado Spring MVC nem Tomcat. O identity-service continua em Spring MVC.

A única rota encaminhada é `GET /api/v1/identity/foundation`, reescrita para `/actuator/health` do identity-service. O destino vem de `brasea.gateway.identity-base-url` e só é aceito em `127.0.0.1` ou `localhost`. Rotas de operations, production, analytics e bloom não foram ativadas. Não há proxy aberto nem encaminhamento do Actuator completo do identity-service.

## BFF

A fronteira é same-origin. O Vite encaminha `/api` para `http://127.0.0.1:8080`. Não há sessão, cookie de autenticação, client secret, endpoint de login nem token. CSRF permanece ligado para a sessão futura. A ENG-008 é quem deve introduzir Authorization Code, PKCE e cookies.

## Segurança

Deny-by-default nos dois processos. GET de health, liveness e readiness é público. `OPTIONS /api/**` existe para o preflight. O restante exige autenticação. Não há usuário gerado nem senha padrão.

No gateway, headers `X-Organization-Id`, `X-Unit-Id`, `X-User-Id`, `Authorization`, `Cookie` e `Forwarded`/`X-Forwarded-*` enviados pelo cliente são removidos antes do encaminhamento. Eles não provam identidade. CORS aceita somente `http://localhost:5173` e `http://127.0.0.1:5173`, com credenciais, em `/api/**`. Uma origem diferente recebe 403 sem `Access-Control-Allow-Origin`.

No identity-service, a política é transitória: health público e o resto 401. Não é um resource server OAuth2.

## Roles PostgreSQL

O volume existente foi preservado. A `V1` não foi editada. A `V2__identity_runtime_grants` concede `USAGE` no schema `identity` a `identity_app`.

Consulta real depois da subida: `current_user` era `identity_app`; `rolsuper`, `rolbypassrls` e `rolcreatedb` eram falsos. `CREATE TABLE identity.should_not_exist` foi recusado. O histórico do Flyway, lido pela role de migration, contém a linha de criação do schema, a versão 1 e a versão 2. A segunda subida registrou o schema em dia. RLS não foi implementada.

## Correlation ID, erros, timeouts e limites

O header é `X-Correlation-Id`. Valor ausente, com espaço, com quebra de linha ou com mais de 64 caracteres é substituído por um UUID. O valor válido é propagado e devolvido, inclusive no erro. Não é prova de identidade.

Erros usam `application/problem+json`, com `type`, `title`, `status`, `detail`, `instance`, `correlationId` e `code`. A sonda anônima real respondeu 401 com `correlationId` `smoke-001`. Com o identity-service parado, a sonda de teste respondeu 503 e o detalhe não trouxe o endereço interno.

Timeouts locais do cliente HTTP: conexão de 2 segundos e resposta de 10 segundos. O teste com upstream lento recebeu 504. Não há retry, circuit breaker nem rate limit. O limite de header foi exercido com `server.max-http-request-header-size=512B`: um header de 800 caracteres foi recusado.

## Contratos

`contracts/openapi/gateway.v1.yaml` descreve os quatro caminhos implementados. `contracts/openapi/common/problem-details.yaml` descreve o erro. Em 29/11/2026, PyYAML leu o documento OpenAPI 3.1.0, contou 4 paths e não encontrou referência local quebrada. Não foi executado um linter OpenAPI dedicado.

## Observabilidade

Log com o nome do serviço e o correlation id. Métricas HTTP do Actuator ficam na base do Micrometer já trazida pelo stack. Não foi instalado Prometheus, Grafana, Loki nem Tempo. Authorization, cookie e senha não entram no log de erro devolvido ao cliente.

## Frontend

O proxy `/api` e o pré-carregamento dos módulos de acesso são as únicas mudanças de aplicação. Layout, Poppins, temas e componentes aprovados permanecem. O formulário de senha não chama o gateway.

A primeira `pnpm test`, enquanto o Maven ainda ocupava a máquina, falhou em `auth-experience.test.tsx` e `shell.test.tsx`: a tela ainda mostrava “Carregando”. O pré-carregamento passou a usar os mesmos módulos que o roteador importa e a esperar essa carga antes da navegação. Duas execuções isoladas ficaram em 27/27. A suíte completa seguinte ficou em 142/142. Isso não prova que a disputa de CPU desapareceu para sempre.

O contraste dos selos aprovados do painel continua como dívida. Eles não foram recoloridos. Não há declaração de conformidade WCAG.

## Testes e smoke

- Identity: `.\mvnw.cmd -B verify`, 3 testes, BUILD SUCCESS.
- Gateway: `.\mvnw.cmd --version` mostrou Maven 3.10.2 e Java 25.0.4.1. `.\mvnw.cmd -B verify`, 13 testes executados e 1 ignorado, BUILD SUCCESS.
- Sonda ao vivo, `BRASEA_GATEWAY_LIVE=true`, identity no ar: 1 teste, BUILD SUCCESS.
- A mesma sonda com o identity parado: 503 `SERVICE_UNAVAILABLE`.
- Identity religado: schema em dia e a sonda voltou a BUILD SUCCESS.
- Frontend: typecheck, lint, format:check, tokens:check e build concluídos. `pnpm test` 142/142. `pnpm test:e2e` 69/69. Build em 3,39 s. Entrada `index` 368,38 kB (117,45 kB gzip). CSS 75,21 kB (12,82 kB gzip).
- `scripts/verify-foundation.ps1`: REQUIRED PASS, exit 0. Maven global continua ausente.

URLs conferidas em 29/11/2026, com os processos no ar:

- `http://127.0.0.1:8080/actuator/health`, liveness e readiness: 200, `status` UP, com `X-Correlation-Id`.
- `http://127.0.0.1:8080/api/v1/identity/foundation` anônimo: 401, `application/problem+json`, correlation `smoke-001`.
- `http://127.0.0.1:8080/api/v1/operations/orders` anônimo: 401. Não foi encaminhado.
- Preflight de `http://localhost:5173`: 200 e `Access-Control-Allow-Origin` dessa origem.
- Preflight de `https://evil.example`: 403, sem essa origem.
- `http://127.0.0.1:8081/actuator/health`, liveness e readiness: 200. Outro caminho: 401.

Ao final, continuam em escuta: Vite `::1:5173`, PostgreSQL `127.0.0.1:5438`, gateway `127.0.0.1:8080`, identity `127.0.0.1:8081`, Keycloak `127.0.0.1:8180` e `127.0.0.1:9190`, Kafka `127.0.0.1:9092`. Nenhum volume foi apagado.

## Scripts e CI

Ordem local: infraestrutura, identity-service, gateway, frontend. Scripts novos: `scripts/run-gateway.ps1`, `scripts/run-gateway.sh` e `scripts/verify-gateway.ps1`. `scripts/verify-backend.ps1` verifica os dois serviços. `scripts/run-identity.ps1` passa as duas roles e não imprime senha.

`.github/workflows/backend-foundation.yml` tem matriz `identity-service` e `gateway`, Java 25, cache Maven e `./mvnw -B verify`. Permissão só de leitura. Não há deploy nem secret. O workflow não rodou no GitHub.

## Aviso do Flyway

O POM pai do Flyway 12.11.0 declara os repositórios `flyway-community-db-support` e `MavenFeed`. O Maven 3.10 pede `/.meta/prefixes.txt` e recebe 401. O build segue e resolve os artefatos pelo Maven Central. Nenhuma credencial ou mirror foi adicionada.

## Quality gate

| Critério | Resultado | Evidência |
| --- | --- | --- |
| CA-001 | PASS | Branch `feat/eng-007-gateway-bff`. |
| CA-002 | PASS | Base `a2af9c8`. |
| CA-003 | PASS | Train 2026.0.0 e Gateway 5.1.0 na documentação oficial. |
| CA-004 | PASS | `.\mvnw.cmd --version`, Maven 3.10.2. |
| CA-005 | PASS | `.\mvnw.cmd -B verify` do gateway, BUILD SUCCESS. |
| CA-006 | PASS | Processo em `127.0.0.1:8080`. |
| CA-007 | PASS | WebFlux documentado. Sem MVC no gateway. |
| CA-008 | PASS | Uma rota allowlist. Destino fora do loopback impede a subida. |
| CA-009 | PASS | Sonda ao vivo 200, 503 e 200 de novo. |
| CA-010 | PASS | YAML e propriedades validadas. |
| CA-011 | PASS | Gateway sem datasource. |
| CA-012 | PASS | Sem regra de negócio. |
| CA-013 | PASS | Spring Security nos dois processos. |
| CA-014 | PASS | `authenticated()` fora da lista pública. |
| CA-015 | PASS | Health, liveness e readiness 200. |
| CA-016 | PASS | Teste não viu `X-User-Id` nem `Authorization` no upstream. |
| CA-017 | PASS | `/api/v1/operations/orders` não foi encaminhado. |
| CA-018 | PASS | Preflight local aceito e origem estranha recusada. |
| CA-019 | PASS | POST autenticado sem token CSRF recebe 403. CSRF não foi desligado. |
| CA-020 | PASS | Sem usuário gerado e sem login fictício. |
| CA-021 | PASS | Flyway em `identity_migrator` e pool em `identity_app`. |
| CA-022 | PASS | Role sem superuser, sem `BYPASSRLS` e sem `CREATE TABLE`. |
| CA-023 | PASS | `.env` fora do Git. O PNG sem licença permaneceu untracked. |
| CA-024 | PASS | Geração, validação e isolamento cobertos. |
| CA-025 | PASS | `smoke-001` e `live-probe-001` voltaram nas respostas. |
| CA-026 | PASS | `application/problem+json` no gateway e no identity. |
| CA-027 | PASS | Upstream lento, 504. |
| CA-028 | PASS | Identity parado, 503. |
| CA-029 | PASS | Rota autenticada desconhecida, 404 no teste. Anônima, 401 antes do encaminhamento. |
| CA-030 | PASS | Header acima de 512 B recusado. |
| CA-031 | PASS | `contracts/openapi`. |
| CA-032 | PASS | YAML 3.1.0 lido e referências locais resolvidas. Sem linter OpenAPI dedicado. |
| CA-033 | PASS | O contrato lista só o que existe. |
| CA-034 | PASS | Proxy `/api` e README. Sem sessão. |
| CA-035 | PASS | Health, liveness e readiness reais. |
| CA-036 | PASS | 13 testes do gateway, mais a sonda ao vivo. |
| CA-037 | PASS | 3 testes do identity. |
| CA-038 | PASS | URLs desta seção. |
| CA-039 | PASS | 142/142 e 69/69 depois da correção. A primeira suíte, sob carga, falhou em 2 testes. |
| CA-040 | PASS | Sem mudança de layout. Capturas da ENG-002 restauradas depois do e2e. |
| CA-041 | PASS | A espera passou a ser a carga dos módulos do roteador. |
| CA-042 | PASS | 401 identificado no POM pai do Flyway. Sem credencial nova. |
| CA-043 | PASS | Workflow preparado. Não executado no GitHub. |
| CA-044 | PASS | Scripts de subida e verificação. |
| CA-045 | PASS | Commits incrementais desta missão. |
| CA-046 | PASS | `CURRENT_STATE.md`. |
| CA-047 | PASS | `ROADMAP.md`. |
| CA-048 | PASS | Nenhum push. |
| CA-049 | PASS | Nenhum merge e nenhum deploy. |
| CA-050 | PASS | Este relatório. |

## Limitações

- Não há login, realm, sessão, token nem API de negócio.
- A sonda técnica só atravessa o gateway quando a chamada já está autenticada. No runtime, isso ainda não existe. A prova usou o suporte de teste do Spring Security, ausente do processo em execução.
- Rate limit distribuído, circuit breaker, tracing e a stack de observabilidade não foram instalados.
- O aviso 401 do Flyway permanece.
- O contraste dos selos aprovados continua pendente.
- A CI não rodou no GitHub.
- A publicação continua sem autorização.

## Próxima missão

BRASEA-ENG-008 — Keycloak & Authentication Integration. Não iniciada.
