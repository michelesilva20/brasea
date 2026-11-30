# identity-service

Fundação técnica do primeiro serviço Spring Boot da BRASEA. O processo valida Java 25, o Maven Wrapper, a configuração externa, o PostgreSQL, o Flyway e os health checks. Também valida access tokens JWT do realm `brasea` destinados à audiência `brasea-identity`. Não há cadastro, organização, unidade nem endpoint de negócio.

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

Spring Security está ativo e nega por padrão. GET de health, liveness e readiness permanecem públicos. `GET /api/v1/identity/whoami` exige um access token RS256 do emissor `http://localhost:8180/realms/brasea`, com audiência `brasea-identity`. ID token, token expirado, emissor errado e audiência errada recebem 401. O perfil de teste usa uma chave RSA exclusiva e não altera o runtime local. Não há organização nem unidade.
