# Infraestrutura local

Docker Compose neste diretório é só desenvolvimento. A produção homologada continua em VPS Linux tradicional (DEC-060), com JARs, Nginx/TLS e systemd. Este Compose não altera essa decisão.

## Versões verificadas em 29/11/2026

| Tecnologia | Versão | Situação |
| --- | --- | --- |
| Java | Temurin 25.0.4.1 LTS | Instalado no host. `JAVA_HOME` já apontava para o Temurin. |
| Spring Boot | 4.2.0 | Estável, Maven Central, 19/11/2026. Java 17 ou superior, compatível até Java 27. Fonte: [System Requirements](https://docs.spring.io/spring-boot/system-requirements.html). |
| Spring Framework | 7.1.0 | Trazido pelo BOM do Spring Boot 4.2.0. |
| Maven | 3.10.2 | Última linha estável 3.x no Maven Central. Maven 4.0.0 ainda estava em release candidate. |
| Maven Wrapper | 3.3.4, tipo only-script | Distribuição oficial `maven-wrapper-distribution`. SHA-1 conferido: `640f7c39ee902b630ada7e77086a6ddb9fceae56`. |
| PostgreSQL | 18.7 | Imagem oficial `postgres:18.7`. Keycloak declara suporte a PostgreSQL 18.x. |
| Driver JDBC | 42.7.14 | Gerido pelo BOM do Spring Boot 4.2.0. |
| Flyway | 12.11.0 | Gerido pelo BOM do Spring Boot 4.2.0. |
| Testcontainers | 2.0.5 | Gerido pelo BOM do Spring Boot 4.2.0. |
| Apache Kafka | 4.4.0 | Imagem oficial `apache/kafka:4.4.0`, KRaft, sem ZooKeeper. |
| Keycloak | 26.8.2 | Imagem oficial `quay.io/keycloak/keycloak:26.8.2`, comando `start-dev`. |
| Spring Cloud | 2026.0.0 | Release train estável para Spring Boot 4.2.0. Usada pelo gateway, não pelo identity-service. |
| Spring AI | Não selecionada | DEC-064 pendente. Nenhum fornecedor de modelo foi escolhido. |
| pgvector | Não habilitada | A imagem oficial do PostgreSQL não inclui a extensão. O banco `brasea_bloom` existe sem tabelas vetoriais. |

O checksum SHA-256 da distribuição `apache-maven-3.10.2-bin.zip`, conferido contra o SHA-512 publicado no Maven Central, está em `services/identity-service/.mvn/wrapper/maven-wrapper.properties`.

## Portas no loopback

| Serviço | Porta | Motivo |
| --- | --- | --- |
| Vite | 5173 | Já em uso pela aplicação frontend. |
| Storybook | 6006 | Convenção existente. |
| Gateway | 8080 | Processo no host, restrito ao loopback. |
| identity-service | 8081 | Processo no host, não no Compose. |
| PostgreSQL | 5438 | A 5432 já estava ocupada. Containers de outros projetos mantiveram 5433, 5434, 5435 e 5444. |
| Kafka | 9092 | Listener de desenvolvimento. Um broker não é alta disponibilidade. |
| Keycloak HTTP | 8180 | `start-dev`, somente localhost. |
| Keycloak management | 9190 | Health da interface de gerenciamento, mapeada da porta 9000 do container. |
| Mailpit | 8025 e 1025 | Captura local de e-mail. Não envia mensagem para fora. |

## Subir e encerrar

```powershell
powershell -NoProfile -File .\scripts\local-secrets.ps1
powershell -NoProfile -File .\scripts\infra-up.ps1
powershell -NoProfile -File .\scripts\infra-status.ps1
powershell -NoProfile -File .\scripts\kafka-smoke.ps1
powershell -NoProfile -File .\scripts\infra-down.ps1
```

`infra-down` não remove volumes. Não há `docker system prune`.

No Linux, a geração de credenciais é `sh scripts/local-secrets.sh`. Os comandos de Compose, a partir da raiz do repositório:

```bash
docker compose --project-directory infra/compose --env-file infra/compose/.env -f infra/compose/compose.yaml up -d --wait --wait-timeout 240
docker compose --project-directory infra/compose --env-file infra/compose/.env -f infra/compose/compose.yaml ps
docker compose --project-directory infra/compose --env-file infra/compose/.env -f infra/compose/compose.yaml down
```

O arquivo `infra/compose/.env` fica de fora do Git. O exemplo versionado não contém senha. Se o volume do PostgreSQL já foi inicializado, trocar o `.env` não recria roles: o script em `infra/postgres/init` só roda com o volume vazio.

## Bancos e roles

Uma instância, bancos separados, sem foreign key entre eles:

- `brasea_identity`, `brasea_operations`, `brasea_production`, `brasea_analytics`, `brasea_bloom`
- `keycloak`, exclusivo da infraestrutura local do Keycloak

Cada serviço previsto tem role de migration, dona do próprio banco, e role de runtime com `CONNECT`. Nenhuma role de aplicação é `SUPERUSER` ou `BYPASSRLS`. O usuário `brasea_bootstrap` é o administrador criado pela imagem para a inicialização local e não é usuário de runtime. As migrations do Operations aplicam RLS por organização e, nos módulos que exigem escopo de unidade, também por unidade.

O volume do PostgreSQL 18 está em `/var/lib/postgresql`, caminho exigido pela imagem oficial desde o PostgreSQL 18. O dado fica em `/var/lib/postgresql/18/docker`.

## Kafka

Broker único em KRaft. O `CLUSTER_ID` é o identificador de desenvolvimento publicado no exemplo oficial da Apache para um nó, não uma configuração de produção. O smoke test cria o tópico `brasea.foundation.smoke`, publica uma mensagem sintética, consome e apaga o tópico. Não há tópicos de negócio nem promessa de entrega exatamente uma vez.

## Keycloak

Configuração identificada como desenvolvimento (`start-dev`), com banco próprio e senha administrativa só no `.env`. O realm de aplicação é `brasea`, com cliente confidencial `brasea-gateway` e tema `brasea`. O segredo e a senha do usuário sintético ficam só no `.env`. O provisionamento é `scripts/provision-keycloak.ps1`. O RBAC de negócio é mantido pelo Identity e aplica a matriz contextual versionada. Detalhes em `infra/keycloak/README.md`.
