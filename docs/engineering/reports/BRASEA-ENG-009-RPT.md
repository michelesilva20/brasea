# BRASEA-ENG-009 — Relatório de execução

Status: concluída localmente, com limitações. Data: 30/11/2026.

O identity-service passou a persistir o perfil de negócio da pessoa autenticada. O Keycloak continua dono da autenticação e das credenciais. Não há organização, unidade, permissão, RLS nem publicação em Kafka.

## Workspace e Git

- Workspace: `C:\projetos\brasea`.
- Branch de origem: `feat/eng-008-authentication-integration`.
- Commit-base: `8c5145b`. Ele contém a ENG-008. A base não foi `origin/main` (`8ff0bd7`).
- Branch: `feat/eng-009-identity-domain`.
- Remote: `https://github.com/michelesilva20/brasea.git`, privado. `git fetch origin` foi executado. Sem push, merge ou deploy.

Commits desta missão, do mais antigo ao mais novo:

| Commit | Mensagem |
| --- | --- |
| `a9978b2` | `feat(contracts): definir o contrato do perfil de negocio` |
| `0938451` | `feat(identity): persistir o perfil de negocio da pessoa autenticada` |
| `2358ae4` | `feat(gateway): encaminhar o perfil autenticado com TokenRelay` |
| `97a5dc4` | `feat(web): apresentar Minha conta com o perfil persistido` |

O commit de documentação registra este relatório. O commit seguinte apenas grava o hash desse commit.

## Modelo de domínio

`UserProfile` é o aggregate root, sem setter público. `ExternalIdentity` guarda issuer e subject. `DisplayName` aceita de 2 a 80 caracteres, depois de aparar e colapsar espaços. `ProfileStatus` tem `ACTIVE` e `SUSPENDED`. O provisionamento começa em `ACTIVE`, versão 0.

A identidade externa nasce do JWT já validado e não muda nas operações comuns. O nome de apresentação pertence à BRASEA e não é recolocado a partir do token depois da criação. O e-mail é uma cópia das claims: só é atualizado quando o token traz um e-mail diferente, e `emailVerified` só fica verdadeiro quando a claim é o booleano verdadeiro. A página local não escreve o e-mail de volta no Keycloak. E-mail e username não identificam a pessoa e não vinculam contas de issuers diferentes.

Um perfil suspenso pode ser consultado e não pode ser renomeado. Não há API para suspender. A suspensão de teste é feita por fixture no PostgreSQL, fora da role de runtime. Isso não desativa a conta no Keycloak.

O perfil é a identidade global da pessoa na BRASEA. Não há `organization_id`. RLS não foi implementada.

## Arquitetura

O domínio não importa Spring nem JPA. Os casos de uso são `EnsureUserProfile`, `GetCurrentUserProfile` e `UpdateCurrentUserProfile`. A porta é `ProfileStore`. O adaptador JPA e o controller ficam fora do domínio. DTOs de resposta não carregam token. O corpo do `PATCH` é um mapa e só é aceito quando a única chave é `displayName` com valor textual.

ArchUnit não foi introduzido. A independência do domínio foi exercida por `UserProfileTest`, que não sobe o Spring.

## Migrations e privilégios

V1 e V2 não foram alteradas. `V3__create_user_profiles` cria `identity.user_profiles` e `identity.profile_audit`. A unicidade é `(external_issuer, external_subject)`. Há checks de status, versão, tamanhos e de `updated_at >= created_at`.

`identity_migrator` continua no Flyway. `identity_app` recebe SELECT, INSERT e UPDATE em `user_profiles`, e somente SELECT e INSERT em `profile_audit`. No banco local, `has_table_privilege` confirmou escrita no perfil e negou UPDATE e DELETE da auditoria. O teste de integração recusou `CREATE TABLE` e `DELETE` da auditoria e do histórico do Flyway para a role de runtime. `ddl-auto` permanece `none`. Flyway clean não foi executado. Volumes não foram apagados.

Na subida local, o Flyway validou 4 migrations, estava na versão 2 e aplicou a versão 3. Uma consulta posterior mostrou as versões em branco, 1, 2 e 3, todas com sucesso.

## Provisionamento, concorrência e auditoria

`brasea.identity.provisioning-enabled` é `false` em `application.yml` e `true` em `application-local.yml` e `application-test.yml`. Isso autoriza o primeiro perfil no ambiente local. Não autoriza organização nem produção. Se o perfil já existe, ele é devolvido mesmo com o provisionamento desligado. O `GET` não cria.

A inserção usa uma transação nova. A violação da chave única vira `ProfileAlreadyExistsException` e o caso de uso relê o perfil. Duas gravações simultâneas do mesmo subject no Testcontainers produziram uma linha; o PostgreSQL registrou a violação de `user_profiles_external_identity_key`.

A concorrência de atualização usa `@Version` e `If-Match` com a versão entre aspas. Sem `If-Match`, 428. Com versão antiga, 412. O código é `PROFILE_VERSION_CONFLICT`.

A auditoria grava `PROFILE_PROVISIONED` e `PROFILE_UPDATED` na mesma transação, com ator, correlation id e nomes dos campos. Não grava senha, token nem o valor antigo. Não há evento Kafka nem dual write.

## Contratos e segurança

`contracts/openapi/identity.v1.yaml` descreve GET, PUT e PATCH de `/api/v1/identity/profiles/me`, com bearer JWT. O gateway descreve os mesmos caminhos com o cookie `BRASEA_SESSION` e marca os caminhos públicos com `security: []`.

Redocly CLI 2.14.0, configuração recomendada, em 30/11/2026:

```text
Woohoo! Your API descriptions are valid.
You have 12 warnings.
```

Os avisos são `info-license`, `operation-2xx-response` e `operation-4xx-response`. Nenhum erro. O linter não foi instalado dentro do repositório.

O identity-service continua resource server, sem sessão e sem CSRF. A fronteira CSRF é o gateway. `PUT` e `PATCH` do perfil sem CSRF no gateway recebem 403. O CORS passou a permitir `If-Match`. A rota nova só existe com OIDC ligado e só para o caminho exato, métodos GET, PUT e PATCH, com TokenRelay.

Códigos de problema: `PROFILE_NOT_FOUND` 404, `PROFILE_PROVISIONING_DISABLED` 403, `PROFILE_SUSPENDED` 403, `PROFILE_VALIDATION_FAILED` 400, `PROFILE_VERSION_CONFLICT` 412 ou 428. O correlation id segue no cabeçalho e no corpo. Não há stack trace na resposta.

## Frontend

A experiência ficou em `apps/web/src/experiences/account`. Não foi criada árvore `features/` nem TanStack Query. Minha conta compõe `PageContainer`, `PageHeader`, `SectionCard`, `Input`, `Button`, `Badge`, `ErrorState` e `Skeleton`. Não há componente novo em `packages/ui`, então não há story nova. O build do Storybook 10.6.9 concluiu.

`/app/account` mostra o nome persistido, as iniciais, o e-mail quando a API o envia, o estado de verificação só quando o e-mail existe, e a frase “Nenhuma organização disponível para este perfil.” O `GET` não provisiona. O botão “Criar meu perfil” faz o `PUT`. A edição pede confirmação da API antes do sucesso e recarrega o perfil no conflito. A barra autenticada usa o nome do perfil quando ele existe e o logout real. Helena Lima e Forno 27 permanecem só na pré-visualização.

O bundle de produção ficou com a entrada em 368,53 kB (117,46 kB gzip) e o CSS em 75,77 kB (12,89 kB gzip). `AccountPage` saiu em chunk de 3,98 kB (1,58 kB gzip).

## Testes executados

| Comando | Resultado |
| --- | --- |
| `services/identity-service` `.\mvnw.cmd -B verify` | 15 testes, 0 falhas. BUILD SUCCESS. `IdentityFoundationIT` 3, `InvalidDatasourceConfigurationTest` 1, `UserProfileTest` 5, `UserProfileIT` 6. |
| `services/gateway` `.\mvnw.cmd -B verify` sob carga | 17 testes, 1 falha, 1 ignorado. A falha foi 504 na sonda `GET /api/v1/identity/foundation`, em 3,774 s. |
| `services/gateway` `.\mvnw.cmd -B "-Dtest=GatewayFoundationTest" test` | 9 testes, 0 falhas. BUILD SUCCESS. |
| `services/gateway` `.\mvnw.cmd -B verify` na repetição | 17 testes, 0 falhas, 1 ignorado. BUILD SUCCESS. |
| `pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm tokens:check` | exit 0. O format falhou primeiro em 6 arquivos; o Prettier corrigiu e a repetição passou. |
| `pnpm test` sob carga | 12 falhas por timeout e 12 testes de autenticação ignorados porque o `beforeAll` estourou 10 s. |
| `pnpm test` sem carga paralela | 14 arquivos, 146 testes, exit 0. |
| `pnpm exec vitest run` da conta e da sessão, depois do ajuste do cabeçalho | 2 arquivos, 15 testes, exit 0. |
| `pnpm test:e2e` | 58 aprovados e 8 timeouts na primeira passagem, em 10,0 min. |
| `pnpm exec playwright test --last-failed` | 8 aprovados, exit 0, em 52,4 s. |
| `pnpm build` | concluído em 4,13 s. |
| `pnpm build-storybook` | concluído. |
| `scripts/verify-foundation.ps1` | REQUIRED PASS. |
| `scripts/verify-profile.ps1` | exit 0. Sem impressão de senha, cookie ou token. |

A primeira `pnpm test` e a primeira e2e rodaram junto com Maven e com os processos locais. As repetições, com a máquina mais livre, passaram. A repetição completa do gateway também passou. O contraste conhecido dos selos do painel não foi recolorido e o teste do painel continuou aceitando só essa dívida.

O workflow `.github/workflows/backend-foundation.yml` já executa `./mvnw -B verify` nos dois serviços. Não foi disparado no GitHub. Não houve alteração de CI nem secret no workflow.

## Fluxo real

Serviços no momento da prova: identity `http://127.0.0.1:8081/actuator/health` 200, gateway `http://127.0.0.1:8080/actuator/health` 200, frontend `http://localhost:5173/login` 200. A subida do identity, já incluindo a migration V3, levou 54,53 s. A do gateway levou 37,195 s. Não há medição separada da consulta do perfil.

`scripts/verify-profile.ps1` imprimiu:

```text
perfil provisionado id=1eec6b79-8c7e-4b85-830c-1e3c762b10ed status=HTTP/1.1 201 Created
perfil atualizado sem trocar o id
mesmo perfil apos logout e novo login
Fluxo real de perfil concluído sem exibir segredos.
```

Depois das capturas, que salvaram de novo o mesmo nome, o PostgreSQL continuou com uma linha: status `ACTIVE`, versão 4, e-mail presente e `email_verified` verdadeiro. A auditoria tinha 1 `PROFILE_PROVISIONED` e 4 `PROFILE_UPDATED`, o último com `changed_fields = displayName`.

A segunda identidade foi provada no `UserProfileIT`, com PostgreSQL real e JWTs distintos: subjects diferentes recebem ids diferentes, e um cabeçalho `X-User-Id` falsificado não abre o perfil de outro subject. Não foi criado um segundo usuário no Keycloak. O fluxo do navegador usou somente `brasea.dev`.

## Creative QA

Capturas em `docs/engineering/evidence/BRASEA-ENG-009/`, geradas por `scripts/capture-account.mjs`. Rolagem horizontal medida: workspace 0, conta 0, mobile 0.

- Área autenticada sem organização.
- Minha conta clara, escura, edição, feedback “Nome atualizado.”, carregamento e erro.
- Tablet 768 e mobile 390.
- Pré-visualização preservada, com o aviso de dados de exemplo, Helena Lima e Forno 27.

O cabeçalho autenticado foi empilhado abaixo de 640 px para a frase de organização não comprimir a navegação. A captura mobile foi refeita depois disso.

## Critérios de aceitação

| Critério | Resultado |
| --- | --- |
| CA-001 a CA-022 | PASS |
| CA-023 a CA-041 | PASS |
| CA-042 a CA-053 | PASS |
| CA-054 | PASS, com a limitação abaixo |
| CA-055 a CA-072 | PASS |

CA-035 foi comprovado no teste de integração com duas identidades sintéticas e persistência real. O navegador local não autenticou uma segunda conta Keycloak.

CA-054: os testes axe já existentes de login e da Visão geral passaram na repetição. A página Minha conta tem rótulo no campo, botões nomeados, estado de erro e ausência de rolagem horizontal. O axe não foi executado em `/app/account`. Não há declaração de conformidade WCAG.

CA-062: o catálogo foi construído. Não há story nova porque não há componente novo na biblioteca.

## Limitações

- Não há organização, unidade, membership, RBAC nem RLS.
- A sessão do gateway continua em memória. Redis não foi instalado.
- O link de recuperação capturado na ENG-008 não foi consumido. A senha de desenvolvimento não foi trocada.
- Não foram acrescentados testes negativos de state ou nonce além dos já existentes.
- ArchUnit não foi adicionado.
- A licença da fotografia gastronômica continua pendente. O arquivo não foi copiado. O PNG de costela sem licença continua fora do Git.
- A publicação comercial continua bloqueada. Não houve push.

## Próxima missão

BRASEA-ENG-010 — Organizations & Business Units. Organização, unidade, vínculo do proprietário e o primeiro onboarding empresarial. Não foi implementada nesta missão.
