# BRASEA-ENG-010 — relatório

Status: concluída localmente em 30/11/2026, com limitações. A organização, a unidade e o vínculo OWNER existem no identity-service, com RLS, onboarding real e isolamento entre duas identidades. Não houve push, merge nem deploy. A ENG-011 não foi iniciada.

## Registro da execução parcial

O trecho abaixo é o estado registrado antes do quality gate. Os resultados seguintes o substituem onde houver conflito.

A branch `feat/eng-010-organizations-business-units` nasceu de `feat/eng-009-identity-domain` em `38993ec`. Os commits de implementação foram `bc438f2`, `e2d3b02`, `030ff11`, `bee8b55` e `91cbbe2`. O relatório parcial `dae826b` ainda dizia que o volume local estava em V3 e que não havia `mvnw verify` integral, Redocly, axe, captura nem duas contas Keycloak.

## Branch e HEAD

- Branch: `feat/eng-010-organizations-business-units`.
- Remote: `https://github.com/michelesilva20/brasea.git`, sem push. `origin/main` permanece em `8ff0bd7`.

Commits desta missão, do mais antigo ao mais novo:

| Commit | Mensagem |
| --- | --- |
| `bc438f2` | `fix(identity): evitar auditoria de perfil sem mudanca` |
| `e2d3b02` | `feat(contracts): definir a API de organizacao e unidade` |
| `030ff11` | `feat(identity): criar organizacao, unidade e vinculo de proprietario` |
| `bee8b55` | `feat(gateway): expor rotas protegidas de organizacao e unidade` |
| `91cbbe2` | `feat(web): integrar onboarding e contexto empresarial autorizado` |
| `dae826b` | `docs(engineering): registrar a execucao parcial da ENG-010` |
| `561552e` | `fix(identity): restringir o bootstrap ao criador da organizacao` |
| `3e84009` | `fix(ui): manter o selo legivel no escuro e o seletor em 320 px` |
| `1b44467` | `chore(contracts): validar OpenAPI com Redocly reproduzivel` |
| `4574168` | `test(identity): verificar as fronteiras do dominio com ArchUnit` |
| `239af43` | `test(web): registrar a verificacao ao vivo do onboarding` |

O relatório de encerramento entra no commit seguinte a `239af43`. O PNG de costela continua sem rastreamento e fora do commit.

## Migration local

Antes do boot, o volume `brasea_identity` em `127.0.0.1:5438` estava na V3, com um perfil: `1eec6b79-8c7e-4b85-830c-1e3c762b10ed`, nome “Usuário da plataforma”, ACTIVE, versão 4. `identity_app` e `identity_migrator` não são superuser e não têm `BYPASSRLS`.

O identity-service foi reiniciado pelo `scripts/run-identity.ps1`. O Flyway aplicou uma migration, a V4, e preservou V1–V3. A segunda subida respondeu “Schema identity is up to date. No migration necessary.” O perfil anterior permaneceu. As tabelas empresariais ficaram com dono `identity_migrator`, RLS habilitada e forçada. `identity_app` recebe SELECT/INSERT nas tabelas empresariais e UPDATE só nas colunas mutáveis de `organizations` e em `business_units`. Não há UPDATE/DELETE de auditoria, membership nem idempotência.

No momento deste relatório o identity está de novo em `127.0.0.1:8081` e o gateway em `127.0.0.1:8080`. Os dois foram desligados para liberar a máquina e religados depois. A V4 não foi reaplicada.

## RLS e bootstrap

`brasea.bootstrap=organization` existe só para a criação inicial. `set_config` com o terceiro argumento verdadeiro vale apenas na transação. Ele não autentica ninguém.

O modelo de confiança é este: o gateway valida a sessão e faz TokenRelay. O identity-service valida o access token e resolve o perfil ACTIVE pelo issuer e pelo subject persistidos. Só os casos de uso gravam `brasea.profile_id` e, no onboarding, `brasea.bootstrap`. As policies limitam o que `identity_app` consegue ler e gravar. Uma aplicação comprometida que execute SQL arbitrário como `identity_app` ainda pode agir como o perfil cujo id ela mesma informar. O banco não impede esse comprometimento.

A V4 original deixava o bootstrap inserir um OWNER em qualquer organização já existente. Isso foi fechado antes do boot local, ainda na V4, porque ela não tinha sido aplicada no volume. A organização guarda `created_by_profile_id`. A inserção da organização exige que esse campo seja o perfil corrente e que o bootstrap esteja ligado. A leitura durante o bootstrap só alcança a organização criada por esse perfil. O vínculo OWNER só entra se a organização tiver sido criada por ele. Unidade, atualização e auditoria continuam exigindo membership ativa. A idempotência continua presa ao perfil. O UPDATE de `identity_app` não inclui `created_by_profile_id`.

`OrganizationIT` provou, no PostgreSQL 18.7 do Testcontainers e com a role de runtime: bootstrap não lista, não altera, não lê auditoria nem recibo de outro tenant; não cria OWNER nem unidade em organização alheia; a organização inserida e revertida não permanece; a conexão seguinte, sem `set_config`, não vê organização.

## Testes de backend

Identity, a partir de `services/identity-service`:

`.\mvnw.cmd -B verify`

23 testes, 0 falhas, 0 erros, 0 ignorados. BUILD SUCCESS. Exit code 0. Cerca de 1 min 32 s, em 30/11/2026 13:35. Incluiu `IdentityFoundationIT` (3), `InvalidDatasourceConfigurationTest` (1), `OrganizationDomainTest` (3), `OrganizationIT` (4), `UpdateCurrentUserProfileTest` (1), `UserProfileTest` (5) e `UserProfileIT` (6).

Gateway, a partir de `services/gateway`:

`.\mvnw.cmd -B verify`

17 testes, 0 falhas, 0 erros, 1 ignorado. BUILD SUCCESS. Exit code 0. Cerca de 1 min 03 s. O ignorado é `GatewayIdentityLiveIT`, que só roda com `BRASEA_GATEWAY_LIVE=true`. Ele não foi removido e não foi executado nesta passagem. A prova ao vivo ficou no navegador, não nesse teste.

## Onboarding real

Usuário `brasea.dev`, sessão no navegador, senha só no Keycloak. O wizard em `/app/onboarding` gravou “Casa Aurora Desenvolvimento”, segmento café, “Unidade Aurora” em Campinas. A resposta criou organização, membership OWNER ACTIVE do perfil já existente e a unidade. A auditoria ficou com `ORGANIZATION_CREATED`, `OWNER_MEMBERSHIP_CREATED` e `BUSINESS_UNIT_CREATED`. Havia um recibo `create-organization` com HTTP 201. O workspace passou a mostrar o nome real e o texto de proprietário.

Depois, pela mesma sessão: a empresa foi renomeada para “Casa Aurora Editada” e a versão foi de 0 para 1. Salvar de novo não avançou a versão. `If-Match` antigo respondeu 412 `problem+json`. Sem `If-Match`, 428. Organização inexistente, 404. Sem sessão, 401. A unidade foi renomeada para “Unidade Aurora Centro” e “Unidade Aurora Norte” foi cadastrada em Valinhos. Uma segunda organização do mesmo perfil, “Casa Boreal Desenvolvimento”, apareceu no seletor. Trocar para ela removeu a unidade da outra empresa e carregou “Unidade Boreal”. Logout e novo login restauraram Casa Boreal e Unidade Boreal.

O armazenamento do frontend, nessa sessão, tinha `brasea.organization` e `brasea.theme`. `sessionStorage` estava vazio. Não havia token OAuth.

## Idempotência ao vivo

Na sessão autenticada, com CSRF real:

- A mesma chave e o mesmo conteúdo responderam 201 e devolveram a organização original. O banco continuou com uma organização nessa chave.
- A mesma chave com outro conteúdo respondeu 409 `application/problem+json`.
- Corpo inválido respondeu 400 e não gravou recibo de sucesso.
- Papel, `ownerId` e `userProfileId` no corpo responderam 400.
- POST sem CSRF respondeu 403.
- Cabeçalhos `X-Organization-Id`, `X-User-Id` e `X-Unit-Id` não trouxeram organização alheia.
- A chave da primeira organização, usada pelo outro perfil, não devolveu o id dela. Criou uma organização própria desse outro perfil.

## Duas identidades

Foi criado `brasea.isolada` no realm `brasea`, e-mail `brasea.isolada@localhost`, sem papel administrativo. O único papel de realm é `default-roles-brasea`. A senha foi gerada na máquina e gravada só em `infra/compose/.env`, que o Git ignora. A senha de `brasea.dev` não foi alterada.

O perfil B nasceu com `PUT /api/v1/identity/profiles/me` e status 201. Em seguida criou “Casa Isolada Desenvolvimento” e “Unidade Isolada”.

Consulta cruzada, com sessão e CSRF de cada um:

| Pedido | Status |
|---|---|
| A lista as suas: Casa Aurora Editada e Casa Boreal Desenvolvimento | 200 |
| B lista só Casa Isolada Desenvolvimento | 200 |
| A lê a organização de B | 404 |
| B lê a organização de A | 404 |
| A lista unidades de B | 404 |
| B lista unidades de A | 404 |
| A altera B | 404 |
| B altera A | 404 |
| Organização de A com unidade de B | 404 |

A ausência na tela não foi usada como prova. O estado final no PostgreSQL separa os criadores: o perfil de `brasea.dev` é dono de Casa Aurora Editada e Casa Boreal; o perfil de `brasea.isolada` é dono de Casa Isolada e da organização criada pela chave repetida.

## TokenRelay

O Vite encaminha `/api` para `127.0.0.1:8080`. O navegador não enviou `Authorization`. As mutações persistiram no identity-service, que só aceita access token. A resposta da repetição idempotente trouxe `X-Correlation-Id`. A busca nos logs do identity e do gateway não achou `Bearer`, senha nem access token. Os valores de token e cookie não foram copiados para este relatório.

## OpenAPI

`@redocly/cli` `2.14.0` está em `devDependencies`. O comando é `pnpm openapi:lint`. A configuração é `redocly.yaml`, estendendo `recommended`, sem desligar regras. A execução local terminou com exit code 0. O identity ficou com o aviso de licença. O gateway ficou com 11 avisos além desse: health sem 4xx, recusa de método sem 2xx, sessão sem 4xx, e os redirecionamentos 302 de logout, autorização e callback. A licença do produto não foi inventada. A lista de unidades do gateway passou a documentar 401 e 404 em `problem+json`. O cadastro de unidade documenta `Idempotency-Key` e a edição documenta `If-Match`. O job `contracts` foi acrescentado ao workflow local. Esse workflow não foi executado no GitHub.

## ArchUnit

`IdentityArchitectureTest`, com `archunit-junit5` 1.4.1, foi executado em 30/11/2026:

`.\mvnw.cmd -B -Dtest=IdentityArchitectureTest test`

O log registrou `Detected Java version 25.0.4.1`. Foram 4 testes, 0 falhas, 0 erros, 0 ignorados, em 21,22 s. BUILD SUCCESS. Exit code 0. Tempo total 49,401 s, encerrado às 14:20. As regras cobrem domínio sem Spring/JPA, aplicação sem adaptador concreto, web sem persistência e camadas sem ciclo. A dependência e o teste permanecem.

## Frontend

Execução sequencial em 30/11/2026, depois do ArchUnit. O Vite em `5173` e o preview antigo da BRASEA foram encerrados para liberar a máquina. Identity e gateway continuaram no ar. Outro projeto local ocupava `4173`; ele não foi interrompido.

| Comando | Resultado | Duração | Exit |
| --- | --- | --- | --- |
| `pnpm typecheck` | sem erro | 27,9 s | 0 |
| `pnpm lint` | sem erro | 37,9 s | 0 |
| `pnpm format:check` | arquivos no estilo | 14,9 s | 0 |
| `pnpm tokens:check` | tokens atualizados | 3,7 s | 0 |
| `pnpm openapi:lint` | válido, 12 avisos | 16,6 s | 0 |
| `pnpm exec vitest run --maxWorkers=2` | 15 arquivos, 148 testes | 123,5 s | 0 |
| `pnpm exec playwright test --workers=1` com `BRASEA_E2E_PORT=4174` | 66 testes | 251,2 s | 0 |
| `pnpm build` | Vite 8.4.0, 2791 módulos, 3,54 s de build | 8,2 s | 0 |
| `pnpm build-storybook` | Storybook 10.6.9 concluído | 39,6 s | 0 |

O `pnpm test` é `vitest run`. A opção `--maxWorkers` foi passada pelo `pnpm exec` porque o `pnpm test -- --maxWorkers` não a encaminhou. Dois workers foram escolhidos pela memória livre, cerca de 8 GB, sem alterar o timeout de 5000 ms. O Playwright usou um worker. A porta padrão 4173 estava ocupada por um preview de outro projeto, então esta passagem leu `BRASEA_E2E_PORT`. O padrão do arquivo continua 4173.

A entrada de produção ficou em `index` 371,83 kB (118,47 kB gzip) e o CSS em 76,24 kB (12,96 kB gzip). O Storybook avisou chunks acima de 500 kB e diretivas `use client`. O exit code foi 0. O aviso de tamanho não foi desligado.

A suíte e2e regravou as capturas já commitadas de `docs/engineering/evidence/BRASEA-ENG-002-R01/`. Esses arquivos foram restaurados para o commit anterior e não entraram nesta missão.

## Acessibilidade e capturas

Axe nas rotas autenticadas, claro e escuro, em conta, onboarding, workspace, empresa e unidades: a única violação foi contraste do selo `bg-primary/10` em Minha conta no escuro. Esse resultado está em `live-summary.json`, da passagem anterior à correção. O selo de marca passou a usar fundo primário e texto sobre primário quando `data-theme` é escuro. A rechecagem dessa página, pelo `scripts/verify-eng-010-axe.mjs`, ficou sem violação e com overflow 0 em 320 px. Isso não é declaração de conformidade WCAG.

O overflow horizontal medido foi 0 em 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 390×844, 375×667 e 320×700.

Capturas reais em `docs/engineering/evidence/BRASEA-ENG-010/`: etapas 1 a 3 do onboarding, revisão, workspace com a organização persistida, tema escuro, tablet, celular, seletores, configuração, unidades, preview com Helena e o workspace da identidade B. Não foi adicionada fotografia nova.

## Quality gate

Os números seguem a definição original da ENG-010.

| Critério | Definição | Estado |
| --- | --- | --- |
| CA-001 | Branch criada | PASS |
| CA-002 | Base anterior preservada | PASS, a partir de `38993ec` |
| CA-003 | Infraestrutura preservada | PASS |
| CA-004 | Commits incrementais | PASS |
| CA-005 | Organization implementada | PASS |
| CA-006 | BusinessUnit implementada | PASS |
| CA-007 | Membership implementado | PASS |
| CA-008 | Vínculo OWNER | PASS |
| CA-009 | Invariantes verificadas | PASS |
| CA-010 | Arquitetura hexagonal preservada | PASS, ArchUnit 4/4 no Java 25 |
| CA-011 | Migrations criadas | PASS, V4 |
| CA-012 | Migrations anteriores preservadas | PASS |
| CA-013 | Persistência real | PASS, volume local em V4 |
| CA-014 | Integridade referencial | PASS |
| CA-015 | Privilégios mínimos | PASS |
| CA-016 | Optimistic locking | PASS, 412 e 428 ao vivo |
| CA-017 | Auditoria transacional | PASS |
| CA-018 | Organização criada | PASS |
| CA-019 | Primeira unidade criada | PASS |
| CA-020 | Membership atômico | PASS |
| CA-021 | Rollback completo | PASS no `OrganizationIT` |
| CA-022 | Idempotência | PASS |
| CA-023 | Idempotência concorrente | PASS no `OrganizationIT` |
| CA-024 | Conflito de payload | PASS, 409 ao vivo |
| CA-025 | Autenticação real | PASS |
| CA-026 | Membership validado | PASS |
| CA-027 | Perfil suspenso bloqueado | PASS no `OrganizationIT` |
| CA-028 | Mass assignment protegido | PASS, 400 ao vivo |
| CA-029 | Organização alheia inacessível | PASS, 404 |
| CA-030 | Unidade alheia inacessível | PASS, 404 |
| CA-031 | Combinação inválida rejeitada | PASS, 404 |
| CA-032 | RLS implementada | PASS |
| CA-033 | RLS pela role de runtime | PASS |
| CA-034 | Ausência de contexto bloqueada | PASS |
| CA-035 | Reutilização de conexão | PASS |
| CA-036 | CSRF preservado | PASS, POST sem CSRF respondeu 403 |
| CA-037 | TokenRelay preservado | PASS no navegador, sem token no browser |
| CA-038 | Contratos definidos | PASS |
| CA-039 | Contratos validados | PASS local, 12 avisos, CI remota não executada |
| CA-040 | Problem Details | PASS |
| CA-041 | Correlation ID | PASS |
| CA-042 | Rotas do gateway controladas | PASS |
| CA-043 | Onboarding funcional | PASS no navegador |
| CA-044 | Wizard compartilhado | PASS, `Wizard` de `packages/ui` |
| CA-045 | Validação por etapa | PASS |
| CA-046 | Revisão final | PASS |
| CA-047 | Persistência real | PASS |
| CA-048 | OrganizationSwitcher real | PASS |
| CA-049 | BusinessUnitSwitcher real | PASS |
| CA-050 | Gestão de organização | PASS |
| CA-051 | Gestão de unidades | PASS |
| CA-052 | Workspace com contexto real | PASS |
| CA-053 | Preview separado | PASS |
| CA-054 | Tema claro | PASS nas rotas medidas |
| CA-055 | Tema escuro | PASS depois da correção do selo |
| CA-056 | Responsividade | PASS, overflow 0 até 320 px |
| CA-057 | Acessibilidade verificada | PASS no que o axe mediu, sem declaração WCAG |
| CA-058 | Testes de domínio | PASS |
| CA-059 | Testes de integração | PASS |
| CA-060 | Testes de segurança | PASS |
| CA-061 | Testes frontend | PASS, 148/148 |
| CA-062 | E2E real de onboarding | PASS com `brasea.dev` |
| CA-063 | E2E real com duas identidades | PASS com `brasea.isolada` |
| CA-064 | Isolamento persistente | PASS no PostgreSQL |
| CA-065 | Build | PASS |
| CA-066 | Storybook | PASS, com avisos de chunk |
| CA-067 | Creative QA | PASS, capturas da ENG-010 |
| CA-068 | Evidências | PASS |
| CA-069 | Contexto atualizado | PASS |
| CA-070 | Roadmap atualizado | PASS |
| CA-071 | Nenhum secret versionado | PASS |
| CA-072 | Nenhum push não autorizado | PASS |
| CA-073 | Nenhum merge ou deploy | PASS |
| CA-074 | Relatório produzido | PASS |

Fora da numeração: `GatewayIdentityLiveIT` continua ignorado sem `BRASEA_GATEWAY_LIVE=true`. Não foi removido e não foi executado. A prova ao vivo do TokenRelay é o fluxo do navegador.

## Limitações

Não há RBAC, convite, transferência de propriedade, exclusão, cobrança nem evento Kafka. A sessão do gateway continua em memória. A CI do GitHub não foi executada. Os 12 avisos do Redocly permanecem e a licença do produto não foi inventada. A verificação de acessibilidade não é certificado WCAG. A fotografia sem licença confirmada e o PNG de costela continuam fora do versionamento de produto. A próxima missão é a ENG-011 e ela não foi iniciada.
