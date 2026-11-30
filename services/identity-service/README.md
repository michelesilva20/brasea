# identity-service

Fundação técnica do primeiro serviço Spring Boot da BRASEA. O processo valida Java 25, o Maven Wrapper, a configuração externa, o PostgreSQL, o Flyway e os health checks. Não há cadastro, organização, unidade, login nem endpoint de negócio.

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

O script exporta a senha da role `identity_migrator` para o processo. Essa role é dona do banco e executa o Flyway dentro do serviço. A role `identity_app` existe, não é superusuária, não tem `BYPASSRLS` e ainda não é usada pelo processo: não há operação de dados de negócio.

Health, somente no loopback:

- http://127.0.0.1:8081/actuator/health
- http://127.0.0.1:8081/actuator/health/liveness
- http://127.0.0.1:8081/actuator/health/readiness

Não há Spring Security nesta fundação. A ausência de autenticação fica restrita a health e info, na interface de loopback, e não é uma regra `permitAll` para APIs futuras.
