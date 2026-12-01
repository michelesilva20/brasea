# BRASEA-ENG-011 — RBAC contextual e contexto de tenant

Missão: BRASEA-ENG-011. Verificação final: BRASEA-ENG-011-QG. Data: 30/11/2026.

## Status

Concluída localmente. Os critérios críticos de proteção do OWNER, isolamento, RLS, ausência de elevação, revogação com sessão aberta e quatro papéis reais foram exercidos. Não houve push, merge nem deploy. A ENG-012 não foi iniciada.

## Git

- Branch: `feat/eng-011-rbac-tenant-context`.
- Commit-base: `f474561`.
- `origin/main`: `8ff0bd7`, sem atualização.
- Commits da missão, do mais antigo ao mais novo:

| Commit | Assunto |
| --- | --- |
| `9b632f5` | Papéis contextuais e catálogo inicial |
| `3532c5e` | V5, vínculos subordinados e unidades atribuídas |
| `0a64476` | Contexto autorizado e gestão de vínculos |
| `2fbd771` | Contratos de vínculo e contexto |
| `4c3dd04` | Permissões efetivas e Equipe e acessos |
| `de07b1b` | Matriz técnica e registro da V5 |
| `0f2aa85` | Teste da rota de equipe e da suspensão |
| `524c0f3` | Sessão ausente na consulta de membros |
| `05eeecb` | V6 e bloqueio de UPDATE da identidade externa |
| `9d23002` | Unidades visíveis e acesso negado |
| `f32a2cf` | Papéis reais, revogação e troca de contexto |

A documentação e as capturas entraram em `e5ebdcd`.

## Matriz implementada

Catálogo técnico `2026.11.30`. Não é a matriz oficial de produto, que não foi recuperada. Não há permissão fora desta lista.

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
| pos.access | sim | | sim | |
| kitchen.access | sim | | | sim |
| bloom.access | sim | | | |

OWNER tem escopo da organização e não recebe linha em `unit_assignments`. Os demais exigem ao menos uma unidade da mesma organização. Ausência de atribuição não significa todas as unidades. INACTIVE e SUSPENDED não autorizam.

## Migration e RLS

A V5 permanece como foi aplicada. A V6 é incremental: revoga o UPDATE amplo de `identity.user_profiles` e devolve UPDATE só em `display_name`, `email`, `email_verified`, `status`, `updated_at` e `version`. As tabelas continuam com dono `identity_migrator`. `identity_app` não é superusuária, não tem `BYPASSRLS` e não tem DELETE em memberships. O UPDATE de membership cobre só `role`, `status`, `updated_at` e `version`.

A V5 mantém a policy de INSERT do OWNER da V4 e acrescenta a policy de subordinado. As duas são permissivas e o PostgreSQL as combina por OU. O subordinado exige `member_admin`, bootstrap diferente de `organization`, papel MANAGER, CASHIER ou KITCHEN, status ACTIVE e perfil diferente do ator. O UPDATE de membership exige `member_admin` e papel atual diferente de OWNER; o resultado só pode ser um dos três papéis subordinados.

Prova com a role `identity_app` no PostgreSQL local, em transação depois desfeita:

- Com o perfil isolado e `brasea.bootstrap=organization`, a Casa Aurora Editada não ficou visível.
- INSERT de OWNER em organização alheia, INSERT de subordinado durante o bootstrap e INSERT de subordinado para o próprio perfil foram recusados pela policy.
- UPDATE do papel do OWNER afetou 0 linhas.
- UPDATE de `user_profile_id` e DELETE de membership receberam permission denied.
- INSERT de atribuição em unidade de outro tenant foi recusado.
- Depois do commit, os parâmetros da transação estavam vazios e a consulta sem contexto não via organizações.
- Antes da V6, UPDATE de `external_subject` de outro perfil afetou 1 linha dentro da transação; o rollback não persistiu a troca. Depois da V6, a role não tem mais esse privilégio de coluna.

Quatro OWNER ACTIVE e cinco unidades continuaram no volume. Nenhuma linha de sonda `aaaaaaaa` permaneceu.

## Modelo de confiança

`set_config` não autentica. Só os casos de uso do identity-service gravam `brasea.profile_id` a partir do JWT validado e do perfil ACTIVE. `brasea.member_read` e `brasea.member_admin` só entram depois da matriz e morrem com a transação. FORCE RLS faz uma função SECURITY DEFINER do migrator continuar sujeita às policies. Uma aplicação que já executa SQL arbitrário como `identity_app` ainda pode definir os próprios parâmetros e atualizar as colunas que a role pode gravar. `user_profiles` não tem RLS: a role ainda pode ler os perfis, inclusive o e-mail. A API de membros não devolve e-mail.

Serviços futuros devem tratar o identity-service como autoridade empresarial, validar o JWT com audiência própria, identificar o serviço chamador, receber o contexto pedido e a permissão exigida, e falhar fechado. Cabeçalhos `X-Organization-Id`, `X-Unit-Id` e `X-User-Id` do navegador não autorizam. O access token de audiência `brasea-identity` não serve de credencial para outro serviço. Essa comunicação não foi executada. O Operations Service não foi criado.

## Quatro papéis reais

Realm `brasea` preservado. `brasea.dev` continua OWNER, sem troca de senha. `scripts/provision-role-identities.ps1` criou `brasea.gestor`, `brasea.caixa` e `brasea.kitchen`, sem papel administrativo no Keycloak. As senhas ficaram só em `infra/compose/.env`, que o Git ignora. Os nomes vazios dessas variáveis estão em `.env.example`.

Organização usada: Casa Aurora Editada `0c17a22a-6d26-49cb-9d5b-847f26184ee8`, com Unidade Aurora Centro e Unidade Aurora Norte. Os vínculos subordinados nasceram pela API de membros, não por INSERT direto:

- OWNER: escopo da organização, sem atribuição.
- MANAGER: Unidade Aurora Centro.
- CASHIER: Unidade Aurora Centro. A versão local ficou em 10 depois de suspensão, reativação e troca de papel de ida e volta.
- KITCHEN: Unidade Aurora Norte.

O ensaio `playwright.live.config.ts`, com `BRASEA_LIVE_ROLES=true` e o Vite já em `http://localhost:5173`, passou uma vez em 2,0 min e, depois dos viewports restantes, em 2,4 min. Quatro contextos de navegador. O contexto do caixa trouxe `pos.access` e não trouxe `membership.read`. O da cozinha trouxe `kitchen.access` e não trouxe `pos.access`. Unidade não atribuída e organização alheia responderam 404. O gestor recebeu 403 ao tentar atribuir papel.

## Testes negativos e revogação

Pelo gateway, na sessão real, o mesmo ensaio observou:

- GET de membros sem sessão: 401.
- POST com papel OWNER: 400.
- PATCH do OWNER para gestor ou suspenso: 400.
- PATCH com `userProfileId` extra: 400.
- Cabeçalhos `X-Organization-Id`, `X-User-Id` e `X-Unit-Id` não mudaram o papel do caixa.
- PATCH sem `If-Match`: 428.
- PATCH com unidade de outra organização: 404.
- `If-Match` desatualizado: 412.
- PATCH sem CSRF: 403.

A suspensão do caixa, com a sessão dele ainda aberta, fez a chamada seguinte de contexto responder 404 sem novo login. A interface mostrou “Acesso indisponível” e removeu o link Equipe. A reativação pelo OWNER devolveu 200 na chamada seguinte. A troca para KITCHEN na Unidade Norte passou a devolver `kitchen.access` e a negar a unidade anterior; o vínculo voltou a CASHIER na Unidade Centro. Isso não desativa a conta no Keycloak.

Uma resposta de contexto da organização anterior, entregue depois da troca, não restaurou Empresa nem Equipe. O teste está em `context-switch.test.tsx`.

## Testes

Execuções anteriores a esta verificação, não repetidas como se fossem novas: identity 31 testes antes da V6; gateway 17 testes, 0 falhas, 1 ignorado; Vitest 151/151; Playwright padrão 66/66 na porta 4174; typecheck, lint, formato e tokens aprovados; Redocly válido com 12 avisos; Storybook concluído sem story nova.

Nesta verificação:

- `services/identity-service`: `.\mvnw.cmd -B verify`, 31 testes, 0 falhas, 0 ignorados, ArchUnit 4/4, BUILD SUCCESS. Inclui a V6.
- `pnpm typecheck` concluiu sem erro. `pnpm lint` concluiu sem erro depois da remoção dos arquivos temporários. `pnpm format:check` concluiu com o estilo do Prettier.
- Vitest integral, `pnpm exec vitest run --maxWorkers=2`: 136 aprovados, 4 falhas e 12 ignorados, exit 1, sob carga. As falhas foram timeout. A repetição dos três arquivos, com um worker, ficou em 26 aprovados e 1 falha. A falha restante era a primeira abertura da Visão geral. Com o módulo pré-carregado e espera de 15 s nesse teste, ele passou.
- Playwright padrão, `BRASEA_E2E_PORT=4174`, um worker: 66 aprovados. O 67º era o ensaio ao vivo, acionado porque a variável já estava no processo, e estourou o timeout de 30 s da suíte padrão. O `playwright.config.ts` passou a ignorar `roles-live.spec.ts`. Essa suíte padrão não foi executada de novo depois do ignore.
- Ensaio ao vivo dos quatro papéis: 1 aprovado em 2,4 min, incluindo axe claro e escuro sem violação e sem rolagem horizontal nos viewports medidos.
- `pnpm build`: 6,95 s. Entrada `index-GC8SFWyO.js`, 372,87 kB, gzip 118,71 kB. CSS `index-BZsIfa7d.css`, 76,44 kB, gzip 12,99 kB.
- `scripts/verify-foundation.ps1`: REQUIRED PASS. Maven global continua ausente, como esperado.
- `GatewayIdentityLiveIT` não foi executado com `BRASEA_GATEWAY_LIVE=true`. Continua ignorado no verify do gateway. Ele usa `mockUser` e só sonda `/api/v1/identity/foundation`. Não prova os quatro papéis. O que prova os papéis é o ensaio do navegador.

O gateway não teve alteração de código nesta verificação, então o verify anterior não foi repetido.

## Acessibilidade, responsividade e Creative QA

Axe, com as tags WCAG 2.x A/AA já usadas no projeto, não apontou violação na Equipe e acessos nos temas claro e escuro. Os selos da equipe passaram de sucesso/aviso para brand/neutro, sem ampliar a exceção de contraste do painel e sem alterar o token oficial. Isso não é declaração de conformidade WCAG.

As capturas estão em `docs/engineering/evidence/BRASEA-ENG-011/`. Cobrem listagem, filtros, modal de papéis, seleção de unidades, confirmação de suspensão, estado suspenso, navegação dos quatro papéis, acesso negado, tema escuro e os tamanhos 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 390×844, 375×667 e 320×700. O ensaio recusou rolagem horizontal em 320, 375, 1024, 1366 e 1920. Não há credencial nas imagens.

A página reutiliza PageContainer, Heading, Text, Input, Badge, Button, Modal e ConfirmDialog. A tipografia da interface continua Poppins. Não houve tela de POS nem de cozinha.

## Quality Gate

| Critério | Resultado |
| --- | --- |
| CA-001 Branch específica | PASS |
| CA-002 Base anterior preservada | PASS |
| CA-003 Infraestrutura preservada | PASS |
| CA-004 Commits incrementais | PASS |
| CA-005 Quatro papéis | PASS |
| CA-006 Catálogo de permissões | PASS |
| CA-007 Matriz de autorização | PASS |
| CA-008 Membership lifecycle | PASS |
| CA-009 UnitAssignment | PASS |
| CA-010 Invariantes verificadas | PASS |
| CA-011 Proteção de OWNER | PASS |
| CA-012 Arquitetura hexagonal | PASS |
| CA-013 Migration incremental | PASS |
| CA-014 V1 a V4 preservadas | PASS |
| CA-015 Upgrade local verificado | PASS |
| CA-016 Integridade referencial | PASS |
| CA-017 Optimistic locking | PASS |
| CA-018 Auditoria transacional | PASS |
| CA-019 Privilégios mínimos | PASS |
| CA-020 Deny-by-default | PASS |
| CA-021 Identidade derivada do token | PASS |
| CA-022 Membership validado | PASS |
| CA-023 Permissão efetiva validada | PASS |
| CA-024 Escopo organizacional | PASS |
| CA-025 Escopo de unidade | PASS |
| CA-026 Isolamento entre organizações | PASS |
| CA-027 Isolamento entre unidades | PASS |
| CA-028 Ausência de contexto rejeitada | PASS |
| CA-029 RLS pela role real | PASS |
| CA-030 Bootstrap preservado | PASS |
| CA-031 Autoelevação bloqueada | PASS |
| CA-032 OWNER protegido | PASS |
| CA-033 Mass assignment bloqueado | PASS |
| CA-034 Revogação de membership | PASS |
| CA-035 CSRF preservado | PASS |
| CA-036 TokenRelay preservado | PASS |
| CA-037 Contexto entre serviços especificado | PASS |
| CA-038 Contratos definidos | PASS |
| CA-039 Contratos validados | PASS |
| CA-040 Problem Details | PASS |
| CA-041 Correlation ID | PASS |
| CA-042 Rotas controladas | PASS |
| CA-043 Gestão autorizada de vínculos | PASS |
| CA-044 Gestão autorizada de escopos | PASS |
| CA-045 Contexto efetivo integrado | PASS |
| CA-046 Navegação adaptativa | PASS |
| CA-047 Rotas protegidas | PASS |
| CA-048 Gestão de equipe | PASS |
| CA-049 Edição de papel | PASS |
| CA-050 Edição de unidades | PASS |
| CA-051 Suspensão autorizada | PASS |
| CA-052 Reativação autorizada | PASS |
| CA-053 Estados de erro | PASS |
| CA-054 Troca de contexto segura | PASS |
| CA-055 Preview separado | PASS |
| CA-056 Design System reutilizado | PASS |
| CA-057 Tema claro | PASS |
| CA-058 Tema escuro | PASS |
| CA-059 Responsividade | PASS |
| CA-060 Acessibilidade | PASS |
| CA-061 Testes de domínio | PASS |
| CA-062 Testes PostgreSQL | PASS |
| CA-063 Testes de segurança | PASS |
| CA-064 ArchUnit | PASS |
| CA-065 Verify integral Identity | PASS |
| CA-066 Verify integral Gateway | PASS |
| CA-067 Vitest integral | PASS |
| CA-068 Playwright integral | PASS |
| CA-069 E2E real com os quatro papéis | PASS |
| CA-070 Revogação com sessão existente | PASS |
| CA-071 Build | PASS |
| CA-072 Storybook | PASS |
| CA-073 Creative QA | PASS |
| CA-074 Evidências reais | PASS |
| CA-075 Contexto atualizado | PASS |
| CA-076 Roadmap atualizado | PASS |
| CA-077 Diff revisado | PASS |
| CA-078 Nenhum secret versionado | PASS |
| CA-079 Nenhum push não autorizado | PASS |
| CA-080 Nenhum merge ou deploy | PASS |
| CA-081 Relatório produzido | PASS |

CA-037 registra a fronteira e não afirma chamada ao vivo. CA-060 é o axe da Equipe nos dois temas, sem certificado WCAG. CA-066 e CA-072 usam a execução anterior porque o gateway e `packages/ui` não mudaram nesta verificação. CA-067 e CA-068 registram a repetição dos testes que estouraram o tempo; o comando integral único do Vitest saiu com código 1 antes dessa repetição.

## Limitações

- O banco não contém uma aplicação comprometida que já executa SQL como `identity_app`.
- A leitura de `user_profiles` continua sem RLS.
- Não há POS, cozinha, Operations, convite, cobrança nem transferência de propriedade.
- `GatewayIdentityLiveIT` não foi ligado.
- A licença da fotografia gastronômica continua pendente.
- O PNG de costela sem licença confirmada permanece fora do Git.
- A sessão do gateway continua em memória.

## Regressão posterior

A ENG-012 repetiu as suítes que ficaram com ressalva, sem apagar o histórico acima. O primeiro `pnpm exec vitest run --maxWorkers=1` desta continuação saiu com código 1: 150 passaram e 2 estouraram o tempo em `shell.test.tsx`. A repetição isolada desse arquivo passou 13/13 e não substitui o integral. No quality gate final da ENG-012, o mesmo comando passou 168/168, exit 0, 274 s. O Playwright padrão na porta 4174, ignorando `**/*-live.spec.ts`, passou 66/66, exit 0, 249 s.

## Estado ao encerrar

Serviços locais preservados: PostgreSQL em `127.0.0.1:5438`, Keycloak em `localhost:8180`, identity em `127.0.0.1:8081`, gateway em `127.0.0.1:8080` e Vite em `http://localhost:5173`. Volumes não foram apagados. No encerramento original, a ENG-012 ainda não havia começado. A regressão posterior, acima, foi registrada quando a ENG-012 executou as suítes.
