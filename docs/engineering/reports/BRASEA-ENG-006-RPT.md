# BRASEA-ENG-006 — Relatório de execução

Status: concluída localmente, com publicação bloqueada. Data: 29/11/2026.

## Workspace e Git

- Workspace: `C:\projetos\brasea`.
- Branch de origem: `feat/eng-005-application-shell`.
- Commit-base: `d5f6fcd`. Ele é filho de `dc80fce` e contém a ENG-005, inclusive o registro do hash daquele relatório. A base não foi `origin/main` (`8ff0bd7`), porque isso removeria o frontend já entregue.
- Branch: `feat/eng-006-backend-foundation`.
- Remote: `https://github.com/michelesilva20/brasea.git`, privado. `git fetch` nesta sessão não alterou `origin/main`.
- Push, merge e deploy: não realizados. Não houve autorização explícita de push.

Commits desta missão, do mais antigo ao mais novo:

| Commit | Mensagem |
| --- | --- |
| `decd540` | `chore(maven): adicionar Maven Wrapper reproduzivel ao identity-service` |
| `e93c60d` | `test(identity): validar migracao, health e falha de configuracao` |
| `672398b` | `feat(infra): configurar PostgreSQL, Kafka KRaft e Keycloak locais` |
| `1c6c527` | `chore(scripts): automatizar a infraestrutura local e o identity-service` |
| `4977577` | `ci(backend): adicionar verificacao do identity-service` |

Commit de documentação: `845f07c`. O commit seguinte apenas registra este hash no relatório.

## Ambiente

- Java: OpenJDK Temurin 25.0.4.1+1 (2026-08-18 LTS). `javac` 25.0.4.1. `JAVA_HOME` já apontava para `C:\Program Files\Eclipse Adoptium\jdk-25.0.4.101-hotspot\`. Não foi alterado.
- Maven global: ausente, como esperado. Não foi instalado e o PATH não foi alterado.
- Docker CLI 29.5.3. Compose v5.1.4.
- No preflight, o daemon não respondia em `npipe:////./pipe/dockerDesktopLinuxEngine`. O Docker Desktop já instalado foi iniciado. Depois disso, `docker info` informou Server 29.5.3.
- Node 24.16.0 e pnpm 9.15.4 permanecem para o frontend.

## Versões verificadas em 29/11/2026

| Tecnologia | Versão | Estabilidade | Compatibilidade | Fonte |
| --- | --- | --- | --- | --- |
| Spring Boot | 4.2.0 | GA, 19/11/2026, Maven Central | Java 17 até Java 27. Executado em Java 25. | https://docs.spring.io/spring-boot/system-requirements.html e https://spring.io/blog/2026/11/19/spring-boot-4-2-0-available-now |
| Spring Framework | 7.1.0 | Gerido pelo BOM 4.2.0 | Exigido pelo Spring Boot 4.2.0 | BOM `spring-boot-dependencies` 4.2.0 |
| Maven | 3.10.2 | Última estável da linha 3.x no Central em 18/11/2026 | Spring Boot pede Maven 3.6.3 ou superior. Maven 4.0.0 ainda estava em release candidate e não foi usado. | https://repo.maven.apache.org/maven2/org/apache/maven/apache-maven/maven-metadata.xml |
| Maven Wrapper | 3.3.4, only-script | Distribuição oficial | SHA-1 do zip conferido: `640f7c39ee902b630ada7e77086a6ddb9fceae56` | https://repo.maven.apache.org/maven2/org/apache/maven/wrapper/maven-wrapper-distribution/3.3.4/ |
| PostgreSQL | 18.7 | Imagem oficial `postgres:18.7` | Keycloak declara PostgreSQL 18.x. Volume em `/var/lib/postgresql`. | https://github.com/docker-library/docs/blob/master/postgres/README.md e https://www.keycloak.org/server/db |
| JDBC PostgreSQL | 42.7.14 | Gerido pelo BOM | — | BOM Spring Boot 4.2.0 |
| Flyway | 12.11.0 | Gerido pelo BOM | Módulo `flyway-database-postgresql` | BOM Spring Boot 4.2.0 |
| Testcontainers | 2.0.5 | Gerido pelo BOM | Imagem de teste `postgres:18.7` | BOM Spring Boot 4.2.0 |
| Apache Kafka | 4.4.0 | Imagem oficial `apache/kafka:4.4.0` | KRaft, sem ZooKeeper. Um broker local não é alta disponibilidade. | https://kafka.apache.org/community/downloads/ e o Compose oficial em `apache/kafka` tag 4.4.0 |
| Keycloak | 26.8.2 | Imagem oficial `quay.io/keycloak/keycloak:26.8.2` | Java do container é o da imagem. Comando `start-dev`. PostgreSQL 18 é suportado. | https://www.keycloak.org/getting-started/getting-started-docker e https://www.keycloak.org/server/supported-configurations |
| Spring Cloud | Não selecionada | Fora desta entrega | Não há dependência | — |
| Spring AI | Não selecionada | DEC-064 pendente | Não há dependência nem fornecedor | — |
| pgvector | Não habilitada | A imagem oficial do PostgreSQL não inclui a extensão | O banco `brasea_bloom` existe sem tabela vetorial | — |

`.\mvnw.cmd --version` executou Apache Maven 3.10.2 sobre Java 25.0.4.1. O SHA-256 da distribuição `apache-maven-3.10.2-bin.zip` foi conferido localmente depois da conferência do SHA-512 publicado no Central e ficou registrado em `services/identity-service/.mvn/wrapper/maven-wrapper.properties`.

## Estrutura

Só o `services/identity-service` foi criado. Não há agregador Maven e não há os outros microsserviços. O build é independente: `services/identity-service/mvnw.cmd`.

Namespace `dev.emilabs.brasea.identity`. Decisão técnica reversível: os documentos recuperados não definiam um namespace Java.

Não há packages de domínio vazios. O único componente além da aplicação é o filtro de `X-Correlation-Id`, para o identificador futuro de correlação. Não há endpoint de negócio.

## Portas

Todas as publicações novas estão em `127.0.0.1`.

| Uso | Porta | Observação |
| --- | --- | --- |
| Vite | 5173 | Já estava em uso. Não foi reiniciado. |
| identity-service | 8081 | Processo no host. Encerrado depois da verificação. |
| PostgreSQL | 5438 | 5432 estava ocupada por outro processo. 5433, 5434, 5435 e 5444 estavam com containers de outros projetos. Nenhum deles foi parado. |
| Kafka | 9092 | Listener de desenvolvimento. |
| Keycloak HTTP | 8180 | `start-dev`. |
| Keycloak management | 9190 | Porta 9000 do container. |

## PostgreSQL

Projeto Compose `brasea-local`. Imagem `postgres:18.7`. Volume nomeado `brasea_postgres` montado em `/var/lib/postgresql`.

Bancos criados pelo script `infra/postgres/init/01-databases.sh`, que só roda com volume vazio: `brasea_identity`, `brasea_operations`, `brasea_production`, `brasea_analytics`, `brasea_bloom` e `keycloak`.

Cada serviço previsto tem role de migration, dona do próprio banco, e role de runtime com `CONNECT`. A consulta `rolsuper`, `rolbypassrls` e `rolcreatedb` retornou falso para as onze roles. O usuário `brasea_bootstrap` é o administrador da imagem e não é usuário da aplicação.

O processo do identity-service usa `identity_migrator`, porque o Flyway roda dentro do processo e a role de runtime ainda não tem DDL. `identity_app` existe e não é usada. Row-Level Security não está implementado.

Depois de `docker restart brasea-local-postgres-1`, o container voltou healthy e os seis bancos continuavam presentes.

## Kafka

Imagem `apache/kafka:4.4.0`, um nó em KRaft, volume `brasea_kafka`. O `CLUSTER_ID` é o do exemplo oficial de desenvolvimento da Apache para um broker. Não é configuração de produção.

Smoke executado por `scripts/kafka-smoke.ps1`: tópico `brasea.foundation.smoke` criado, mensagem sintética publicada, uma mensagem consumida e tópico removido. A listagem posterior mostrou apenas `__consumer_offsets`.

## Keycloak

`start-dev`, banco `keycloak` exclusivo, credenciais só em `infra/compose/.env`. Não há realm da BRASEA, cliente OIDC nem integração com o React.

Evidências:

- Container `brasea-local-keycloak-1` healthy.
- `http://127.0.0.1:9190/health/ready` retornou 200 e `"status": "UP"`, com os checks Graceful Shutdown e Keycloak Initialized. O corpo não traz um check separado de banco.
- `http://127.0.0.1:8180/realms/master/.well-known/openid-configuration` retornou 200. O issuer foi `http://localhost:8180/realms/master`. Esse é o realm interno do Keycloak, não um realm da BRASEA.
- O health continuou 200 depois do restart do PostgreSQL.

## Secrets

`scripts/local-secrets.ps1` gera `infra/compose/.env` sem imprimir valores. O equivalente Linux é `scripts/local-secrets.sh`. O exemplo versionado tem senhas vazias. `git check-ignore` confirma que `.env` casa com a regra `.env` do `.gitignore`. O arquivo não entrou em nenhum commit.

## Identity service

- Perfis `local` e `test`. Senha só por variável de ambiente.
- `server.address` e a porta 8081 restritos ao loopback. Shutdown gracioso configurado.
- Actuator expõe apenas `health` e `info`. Sem env, beans, heap dump ou loggers.
- Não há Spring Security. A superfície sem autenticação é o health no loopback. Isso não é uma regra de autorização para APIs futuras.
- Flyway é a evolução de schema. Não há `ddl-auto`.
- Migration `V1__identity_schema.sql`: cria o schema `identity` e o comentário de limite. Sem tabela de negócio. O histórico também registra a linha interna `<< Flyway Schema Creation >>`.

Primeira execução: Tomcat na porta 8081, migration versão 1 com sucesso. Health, liveness e readiness em `http://127.0.0.1:8081/actuator/health`, `/liveness` e `/readiness` retornaram 200 e `UP`. O health detalhou PostgreSQL `UP`. A resposta incluiu `X-Correlation-Id`.

Segunda execução: log `Schema "identity" is up to date. No migration necessary.` Readiness 200. O processo foi encerrado ao fim da verificação.

## Testes

`.\mvnw.cmd -B verify` em `services/identity-service`: BUILD SUCCESS em 29/11/2026 21:34. Tests run: 2, Failures: 0, Errors: 0, Skipped: 0.

- Integração, com Docker: `IdentityFoundationIT` sobe `postgres:18.7` via Testcontainers, confere a versão 1 do Flyway, executa a migration de novo sem nova versão e consulta health, liveness, readiness e o correlation id.
- Falha controlada: `InvalidDatasourceConfigurationTest` aponta o datasource para `127.0.0.1:1` e exige que a falha cite essa porta. A mensagem observada foi `Connection to 127.0.0.1:1 refused`.

O build emite aviso ao tentar metadados de repositórios do Flyway que respondem 401 (`flyway-community-db-support` e `MavenFeed`). A compilação e os testes concluíram mesmo assim. Esses repositórios não são da BRASEA.

## Frontend

Nenhum arquivo de `apps/` ou `packages/` foi alterado.

- `pnpm typecheck`: concluído, sem erro.
- `pnpm lint`: concluído, sem erro.
- `pnpm test`, primeira passagem, com a máquina ainda carregada pela infraestrutura: 141/142. O caso que abre o login a partir da pré-visualização ainda via o texto "Carregando".
- `pnpm exec vitest run apps/web/src/app/shell.test.tsx`: 13/13.
- `pnpm test`, repetição: 142/142.
- `pnpm build`: concluído em 2,68 s. `index` 368,38 kB (117,45 kB gzip). CSS 75,21 kB (12,82 kB gzip). Mesmos tamanhos da ENG-005. Sem aviso de chunk acima de 500 kB.

`scripts/verify-foundation.ps1`: REQUIRED PASS, exit 0, em 29/11/2026 21:38. Maven global continua ausente e não falha a fundação.

## CI

`.github/workflows/backend-foundation.yml` usa Temurin 25, cache do setup-java e `./mvnw -B verify`, com permissão `contents: read`. Não há deploy. O workflow não foi executado no GitHub, porque não houve push.

## Quality gate

| ID | Resultado | Evidência |
| --- | --- | --- |
| CA-001 | PASS | Workspace `C:\projetos\brasea`. |
| CA-002 | PASS | Base `d5f6fcd`, que contém `dc80fce`. |
| CA-003 | PASS | Branch `feat/eng-006-backend-foundation`. |
| CA-004 | PASS | Histórico da ENG-005 preservado. |
| CA-005 | PASS | Cinco commits de implementação, mais o commit de documentação. |
| CA-006 | PASS | Temurin 25.0.4.1. |
| CA-007 | PASS | Wrapper 3.3.4 e Maven 3.10.2, com checksum. |
| CA-008 | PASS | `.\mvnw.cmd --version` e `.\mvnw.cmd -B verify`. |
| CA-009 | PASS | Spring Boot 4.2.0 executado em Java 25. |
| CA-010 | PASS | Tabela deste relatório e `infra/README.md`. |
| CA-011 | PASS | Daemon ausente no preflight; depois Server 29.5.3. |
| CA-012 | PASS | `docker compose config --quiet` exit 0. Compose v5.1.4. |
| CA-013 | PASS | `scripts/infra-up.ps1` subiu os três serviços. |
| CA-014 | PASS | `brasea-local-postgres-1` healthy. |
| CA-015 | PASS | Seis bancos e onze roles conferidas. |
| CA-016 | PASS | Roles de runtime separadas do bootstrap, sem superuser e sem `BYPASSRLS`. O processo usa a role de migration. |
| CA-017 | PASS | `brasea-local-kafka-1` healthy. |
| CA-018 | PASS | Smoke de publicação, consumo e remoção do tópico. |
| CA-019 | PASS | `brasea-local-keycloak-1` healthy. |
| CA-020 | PASS | Health 200 e descoberta do realm master 200. |
| CA-021 | PASS | Portas desta seção. |
| CA-022 | PASS | Bancos presentes depois do restart do PostgreSQL. |
| CA-023 | PASS | `services/identity-service`. |
| CA-024 | PASS | Duas subidas. A segunda não reaplicou migration. |
| CA-025 | PASS | Perfis e variáveis. Senha fora do Git. |
| CA-026 | PASS | Health com PostgreSQL UP e log Flyway em PostgreSQL 18.7. |
| CA-027 | PASS | Flyway 12.11.0. |
| CA-028 | PASS | Versão 1 em `identity.flyway_schema_history`. |
| CA-029 | PASS | Health, liveness e readiness 200. |
| CA-030 | PASS | BUILD SUCCESS. |
| CA-031 | PASS | 2 testes Java executados. |
| CA-032 | PASS | Testcontainers executado. Não houve bloqueio. |
| CA-033 | PASS | `.env` ignorado e ausente do status. |
| CA-034 | PASS | Publicações em `127.0.0.1`. |
| CA-035 | PASS | Sem autenticação fictícia e sem realm da BRASEA. |
| CA-036 | PASS | Sem endpoint de negócio. |
| CA-037 | PASS | `start-dev` e perfil `local`. |
| CA-038 | PASS | Scripts de subir, encerrar, status, smoke, secrets e verificação. |
| CA-039 | PASS | README, `infra/README.md` e README do serviço. |
| CA-040 | PASS | `verify-backend.ps1` e a seção de testes. |
| CA-041 | PASS | README atualizado. |
| CA-042 | PASS | `CURRENT_STATE.md` atualizado. |
| CA-043 | PASS | `ROADMAP.md` atualizado. |
| CA-044 | PASS | Frontend não foi editado. Build com os mesmos tamanhos. |
| CA-045 | PASS | Typecheck, lint, Vitest 142/142 na repetição e build. |
| CA-046 | PASS | Diff revisado. O PNG de fotografia sem licença permaneceu untracked. |
| CA-047 | BLOCKED | Sem autorização de push. |
| CA-048 | PASS | Sem merge. |
| CA-049 | PASS | Sem deploy. |
| CA-050 | PASS | Este relatório. |

## Limitações

- O ambiente não está pronto para produção. O Compose não altera a decisão de VPS tradicional.
- pgvector, Spring Cloud, Spring AI, realm, BFF, sessão e contratos de negócio ficam para as missões seguintes. O diretório `contracts/` não existia e não foi inventado.
- A role `identity_app` ainda não é a role do processo.
- O health do Keycloak consultado não lista um check de banco; a disponibilidade do banco foi observada pelo endpoint de descoberta do realm master.
- A primeira suíte Vitest, com a máquina carregada, ficou em 141/142. A repetição ficou em 142/142.
- O workflow de backend não rodou no GitHub.
- Documentos não recuperados e não inventados: Product Bible, PRD, registro integral das 63 decisões e o detalhe da fase AI / DEC-064.

## Próxima missão

BRASEA-ENG-007 — Spring Cloud Gateway & Backend for Frontend. Não iniciada.
