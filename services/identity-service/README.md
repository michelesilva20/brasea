# identity-service

Fundação técnica do primeiro serviço Spring Boot da BRASEA e dono do perfil de negócio. O Keycloak continua dono da autenticação e das credenciais. O processo valida Java 25, o Maven Wrapper, a configuração externa, o PostgreSQL, o Flyway e os health checks. Também valida access tokens JWT do realm `brasea` destinados à audiência `brasea-identity`.

Namespace `dev.emilabs.brasea.identity`. Decisão técnica reversível, registrada na ENG-006: não havia namespace Java definido nos documentos recuperados. Organização, unidade e autorização contextual estão nas seções finais.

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

O script entrega duas senhas ao processo, sem imprimi-las. O Flyway usa `identity_migrator`. O pool de runtime usa `identity_app`. A migration `V2__identity_runtime_grants` concede somente `USAGE` no schema `identity` à role de runtime. Essa role não é superusuária, não tem `BYPASSRLS` e não cria tabelas. O RLS das tabelas empresariais está na seção Autorização contextual.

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

## Autorização contextual

O Keycloak autentica. O vínculo empresarial autoriza. Papéis do realm não substituem `OWNER`, `MANAGER`, `CASHIER` e `KITCHEN`. O catálogo `2026.12.11` é técnico e restritivo: a matriz oficial de produto não foi recuperada e esta versão não é uma decisão estratégica nova. Em relação à `2026.11.30`, a ENG-015 acrescentou apenas `ingredients.read` (OWNER e MANAGER) e `ingredients.manage` (OWNER); `catalog.*` e `inventory.*` não autorizam ingredientes. A ENG-016 (versão `2026.12.08`) acrescentou apenas `inventory.count` (OWNER e MANAGER), para registrar contagem e perda na unidade sem ampliar `inventory.manage`. A ENG-017 (versão `2026.12.09`) acrescentou apenas `recipes.read` (OWNER, MANAGER e KITCHEN: a cozinha consulta as fichas técnicas da organização) e `recipes.manage` (somente OWNER). CASHIER não lê receitas. A ENG-018 (versão `2026.12.10`) acrescentou apenas `costs.read` (OWNER e MANAGER) e `costs.manage` (somente OWNER); `recipes.read` não autoriza custo. A ENG-019 (versão `2026.12.11`) acrescentou apenas `menu.read` (OWNER e MANAGER), `menu.manage` (somente OWNER: incluir e remover itens, preço da unidade e ordem) e `menu.availability` (OWNER e MANAGER: pausar e reativar itens na unidade). O MANAGER só age nas unidades atribuídas. CASHIER e KITCHEN não acessam o cardápio nesta versão.

A decisão exige, juntas, identidade do access token, perfil `ACTIVE`, membership `ACTIVE`, organização ativa, permissão da matriz e escopo. Sem unidade atribuída, o papel subordinado não acessa unidade. Ausência de atribuição não significa todas as unidades. O `OWNER` enxerga as unidades da própria organização e não recebe linha em `unit_assignments`. O fluxo comum não atribui, altera nem suspende `OWNER`.

| Permissão | OWNER | MANAGER | CASHIER | KITCHEN |
| --- | --- | --- | --- | --- |
| organization.read | sim | sim | | |
| organization.update | sim | | | |
| unit.read | sim | sim | sim | sim |
| unit.create / unit.update | sim | | | |
| membership.read | sim | sim | | |
| membership.assign / update / suspend | sim | | | |
| context.read | sim | sim | sim | sim |
| management.access | sim | sim | | |
| catalog.read / inventory.read / analytics.read | sim | sim | | |
| catalog.manage / inventory.manage | sim | | | |
| inventory.count | sim | sim | | |
| ingredients.read | sim | sim | | |
| ingredients.manage | sim | | | |
| recipes.read | sim | sim | | sim |
| recipes.manage | sim | | | |
| costs.read | sim | sim | | |
| costs.manage | sim | | | |
| menu.read / menu.availability | sim | sim | | |
| menu.manage | sim | | | |
| pos.access | sim | | sim | |
| kitchen.access | sim | | | sim |
| bloom.access | sim | | | |

`catalog`, `inventory`, `pos`, `kitchen`, `analytics` e `bloom` existem só na resolução de contexto. Não há endpoint operacional desses módulos.

`GET .../context` e `GET .../units/{unitId}/context` devolvem o resultado da autorização. O objeto não é credencial. `GET/POST .../members` e `GET/PATCH .../members/{membershipId}` exigem a permissão correspondente. O `POST` aceita o UUID exato de um perfil existente, papel subordinado e ao menos uma unidade. Fica desligado fora de `local` e `test` (`brasea.identity.membership-assignment-enabled`). Não há busca por e-mail nem criação de usuário no Keycloak. O `PATCH` exige `If-Match` e só aceita `role`, `status` e `unitIds`.

Suspensão e troca de papel valem na operação seguinte. Não há cache de permissão. A sessão do gateway não guarda o vínculo.

A auditoria, na mesma transação, registra `MEMBERSHIP_CREATED`, `MEMBERSHIP_ROLE_CHANGED`, `MEMBERSHIP_SUSPENDED`, `MEMBERSHIP_REACTIVATED` e `UNIT_ASSIGNMENTS_CHANGED` em `organization_audit`.

## Contexto no banco

`set_config` não autentica. Os casos de uso gravam `brasea.profile_id` a partir do token e do perfil persistido. `brasea.member_read` e `brasea.member_admin` só são ligados depois que a matriz autoriza a leitura ou a gestão, e valem só na transação. `brasea.bootstrap=organization` continua restrito à criação inicial do proprietário. A role `identity_app` não é superusuária e não tem `BYPASSRLS`. Uma aplicação comprometida que execute SQL arbitrário com essa role ainda pode definir esses parâmetros. As policies impedem o que os grants e o `WITH CHECK` recusam, como reescrever um `OWNER` ou gravar papel `OWNER` pelo fluxo subordinado. O banco não impede o comprometimento completo do processo.

A migration V6 retira o UPDATE de `external_issuer` e `external_subject` da role `identity_app`. O nome, o e-mail copiado do token, o status e a versão continuam atualizáveis. Isso não torna o banco uma barreira contra um processo que já executa SQL arbitrário com essa role nas colunas que ela ainda pode gravar.

O operations-service consulta `POST /api/v1/identity/internal/authorization` com o cliente confidencial `brasea-operations` (escopo `authorization.decide`) e o cabeçalho `Brasea-Actor-Token` contendo o access token do usuário. O subject vem só desse JWT. Cabeçalhos `X-Organization-Id`, `X-Unit-Id` e `X-User-Id` do navegador não são autoridade. O access token do gateway sozinho não autoriza a rota interna. Essa rota não é publicada pelo gateway.
