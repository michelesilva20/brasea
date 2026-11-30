# identity-service

Fundação técnica do primeiro serviço Spring Boot da BRASEA e dono do perfil de negócio. O Keycloak continua dono da autenticação e das credenciais. O processo valida Java 25, o Maven Wrapper, a configuração externa, o PostgreSQL, o Flyway e os health checks. Também valida access tokens JWT do realm `brasea` destinados à audiência `brasea-identity`. Não há organização, unidade, RBAC nem RLS.

Namespace `dev.emilabs.brasea.identity`. Decisão técnica reversível, registrada na ENG-006: não havia namespace Java definido nos documentos recuperados.

## Build e testes

Na pasta deste serviço:

```powershell
.\mvnw.cmd --version
.\mvnw.cmd -B verify
```

No Linux e no GitHub Actions o comando equivalente é `./mvnw -B verify`.

O teste de integração usa Testcontainers com a imagem `postgres:18.7`. O teste de configuração inválida espera falha ao apontar o datasource para uma porta fechada.

## Execução local

O PostgreSQL de desenvolvimento escuta em `127.0.0.1:5438`. A 5432 já estava ocupada por outro processo. As portas 5433, 5434, 5435 e 5444 pertenciam a containers de outros projetos e foram preservadas.

```powershell
..\..\scripts\infra-up.ps1
..\..\scripts\run-identity.ps1
```

O script entrega duas senhas ao processo, sem imprimi-las. O Flyway usa `identity_migrator`. O pool de runtime usa `identity_app`. A migration `V2__identity_runtime_grants` concede somente `USAGE` no schema `identity` à role de runtime. Essa role não é superusuária, não tem `BYPASSRLS` e não cria tabelas. RLS não está implementada.

Health, somente no loopback:

- http://127.0.0.1:8081/actuator/health
- http://127.0.0.1:8081/actuator/health/liveness
- http://127.0.0.1:8081/actuator/health/readiness

Spring Security está ativo e nega por padrão. GET de health, liveness e readiness permanecem públicos. `GET /api/v1/identity/whoami` exige um access token RS256 do emissor `http://localhost:8180/realms/brasea`, com audiência `brasea-identity`. ID token, token expirado, emissor errado e audiência errada recebem 401. O perfil de teste usa uma chave RSA exclusiva e não altera o runtime local.

## Perfil de negócio

O agregado `UserProfile` vive em `profile/domain` e não depende de Spring nem de JPA. A identidade externa é o par issuer + subject do JWT já validado. O cliente não escolhe esse par. E-mail e username não identificam a pessoa. Senha, hash e tokens não são persistidos.

`PUT /api/v1/identity/profiles/me` provisiona ou devolve o próprio perfil. `GET` só consulta. `PATCH` altera apenas `displayName` e exige `If-Match` com a versão. Sem o cabeçalho a resposta é 428. Com versão antiga, 412. Campo extra recebe 400. Perfil suspenso pode ser consultado e não pode ser renomeado (403). Não há endpoint para suspender, listar ou abrir perfil de outra pessoa.

O nome de apresentação pertence à BRASEA e não é recolocado a partir do token depois da criação. O e-mail é uma cópia das claims autenticadas, atualizada só quando o token traz um e-mail diferente. `emailVerified` só fica verdadeiro quando a claim é booleanamente verdadeira. A alteração local não escreve de volta no Keycloak.

O provisionamento inicial fica desligado em `application.yml` (`brasea.identity.provisioning-enabled: false`). Os perfis `local` e `test` ligam essa opção. Isso não autoriza organização nem produção. Um perfil já existente continua sendo devolvido mesmo se o provisionamento for desligado depois.

A migration `V3__create_user_profiles` cria `identity.user_profiles` e `identity.profile_audit`. A role `identity_app` recebe SELECT, INSERT e UPDATE no perfil, e somente SELECT e INSERT na auditoria. Não recebe DELETE nem UPDATE da auditoria, nem DDL. O Flyway continua com `identity_migrator`. `ddl-auto` permanece `none`.

A auditoria grava `PROFILE_PROVISIONED` e `PROFILE_UPDATED` na mesma transação da alteração, com o correlation id e os nomes dos campos, sem valores nem tokens. Não há publicação em Kafka.

O identity-service é resource server sem estado e sem CSRF. A proteção CSRF fica no gateway, que é a única entrada do navegador.
