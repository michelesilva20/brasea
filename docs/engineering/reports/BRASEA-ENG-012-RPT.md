# BRASEA-ENG-012 — Intelligent Workspace

Status: concluída localmente em 30/11/2026. Sem push, merge ou deploy.

## Git

- Branch: `feat/eng-012-intelligent-workspace`
- Origem: `feat/eng-011-rbac-tenant-context`
- Commit-base: `e8ca69d` (`e8ca69d8c4564caf3c40ab01f81fc2951e40dbc2`)
- Código verificado no quality gate: `21fcebd` (`21fcebd0f93af1f00a43e3fb8827719eb1ea5f61`)
- Remote: `https://github.com/michelesilva20/brasea.git`
- `origin/main`: `8ff0bd7`

Commits desta missão, do mais antigo ao mais novo:

- `464d814` feat(workspace): establish typed experience registry
- `7befe03` feat(workspace): implement contextual application launcher
- `5b39529` fix(workspace): alinhar o contexto e o hero do workspace
- `ae531c2` test(auth): verify workspace with real business roles
- `21fcebd` fix(workspace): derivar a continuidade sem estado extra

O commit de documentação é posterior a `21fcebd` e não altera o frontend. O PNG sem licença confirmada continua fora do Git.

## Regressão da ENG-011

O primeiro `pnpm exec vitest run --maxWorkers=1`, antes de a interface nova entrar na suíte, saiu com código 1 em 374 s: 150 passaram e 2 estouraram o tempo em `apps/web/src/app/shell.test.tsx`. A repetição isolada desse arquivo passou 13/13 em 36 s. Essa repetição não é um integral limpo. O quality gate final, já com o workspace, passou 168/168. O Playwright padrão não executou `roles-live.spec.ts` nem `workspace-live.spec.ts`. As capturas da ENG-002 sobrescritas pelo creative-qa foram restauradas com `git checkout`. O histórico original da ressalva permanece no relatório da ENG-011.

## Arquitetura

`/app/workspace` é a central autenticada e não reutiliza o Management Dashboard de `/preview`. A casca autenticada continua sendo `AuthenticatedFrame`, com `BusinessSwitchers`, busca e o alternador de experiências. `ApplicationShell` permanece só na pré-visualização.

O catálogo `apps/web/src/experiences/workspace/catalog.ts` alimenta o workspace, a Command Palette e o Application Switcher. Cada experiência tem disponibilidade própria: `AVAILABLE`, `NOT_IMPLEMENTED`, `TEMPORARILY_UNAVAILABLE`, `UNAUTHORIZED` ou `MISSING_CONTEXT`. Permissão concedida não torna um módulo implementado.

Nesta entrega, só estes destinos navegam: Minha conta, organização, unidades e equipe, conforme a permissão efetiva. Management, POS, Kitchen e Bloom ficam visíveis apenas para quem tem a permissão correspondente e não possuem link.

## Papéis

A matriz `2026.11.30` não foi ampliada. O proprietário vê as quatro experiências como ainda não disponíveis e os quatro destinos reais. O gestor vê Management ainda não disponível, Minha conta e equipe, sem Empresa nem Unidades. O caixa vê POS ainda não disponível e Minha conta. A cozinha vê Kitchen ainda não disponível e Minha conta.

## Contexto e continuidade

Organização e unidade vêm do `BusinessProvider`. A preferência `brasea.workspace.destination` guarda só o identificador da experiência. Ela é restaurada quando o destino está `AVAILABLE` e é apagada quando o contexto autorizado já carregou e o destino deixou de estar disponível. Não há token nem dado empresarial nesse armazenamento. Uma resposta antiga de contexto continua sendo descartada pelo provider, coberto pelo teste de troca de contexto que permanece na suíte.

A revogação continua valendo na próxima consulta protegida. O workspace trata lista vazia com preferência de organização gravada como acesso indisponível, sem oferecer onboarding. Esta missão não repetiu o clique de suspensão já provado na ENG-011.

A captura `sem-organizacao.png` usa uma resposta `[]` interceptada no navegador, depois de limpar a preferência local. Não existe identidade sintética sem organização. As demais capturas usam a sessão e os dados reais.

## Direção visual

Hero compacto com o logotipo oficial, a saudação do perfil real, a organização, a unidade e o Bloom de quatro pétalas. Sem fotografia. Os cards reutilizam `Card`, `Badge` e `MotionReveal`. O estado usa texto, não só cor. Temas claro e escuro. A pré-visualização não foi redesenhada.

## Qualidade

Comandos sequenciais em 30/11/2026, exit code 0:

| Comando | Resultado | Duração |
| --- | --- | --- |
| `pnpm typecheck` | exit 0 | 29 s |
| `pnpm lint` | exit 0 | 51 s |
| `pnpm format:check` | exit 0 | 15 s |
| `pnpm tokens:check` | exit 0 | 3 s |
| `pnpm openapi:lint` | válido, 12 avisos | 35 s |
| `pnpm exec vitest run --maxWorkers=1` | 20 arquivos, 168 testes, 0 falhas | 274 s |
| `pnpm exec playwright test --workers=1` com `BRASEA_E2E_PORT=4174` | 66 passaram, 0 falhas; suíte ao vivo ignorada | 249 s |
| `pnpm build` | exit 0 | 7 s |
| `pnpm build-storybook` | exit 0 | 30 s |

Entrada anterior: `index-GC8SFWyO.js` 372,87 kB, gzip 118,71 kB; CSS 76,44 kB, gzip 12,99 kB. Entrada deste gate: `index-CWMPaG77.js` 374,41 kB, gzip 119,14 kB; CSS `index-6DNvk2cm.css` 76,95 kB, gzip 13,10 kB. O workspace autenticado fica no chunk `AuthenticatedHomePage-B-5UXoA3.js`, 7,15 kB, gzip 2,51 kB.

O ensaio ao vivo `workspace-live.spec.ts`, com `BRASEA_LIVE_ROLES=true` e sem subir outro servidor, passou em 2,0 min na terceira execução. A primeira, de 39 s, falhou por um localizador ambíguo e não gerou a evidência final. A segunda passou em 1,7 min, antes do ajuste do cabeçalho. A terceira é a das capturas atuais. Axe no workspace do proprietário, claro e escuro, retornou zero violações. Isso não é certificado WCAG. Overflow falso em 1920, 1366, 1024, 768, 390, 375 e 320.

O backend não foi alterado. Migrations V1 a V6 permanecem. O verify dos serviços Java não foi repetido. `scripts/verify-foundation.ps1` em 30/11/2026: REQUIRED PASS. O Maven global continua ausente, como esperado.

## Evidências

`docs/engineering/evidence/BRASEA-ENG-012/`: proprietário claro e escuro, gestor, caixa, cozinha, seletores, alternador, busca, continuidade, acesso direto negado, gateway indisponível por aborto da lista de organizações, ausência de organização interceptada, notebook, tablet e mobile.

## Limitações

- POS, Kitchen, Bloom e Operations não existem.
- Não há notificações reais na área autenticada.
- A revogação não é por push.
- A captura sem organização é uma lista interceptada.
- A licença da fotografia gastronômica continua pendente.
- A sessão do gateway continua em memória.
- `GatewayIdentityLiveIT` permanece ignorado.

## Critérios

| Critério | Resultado |
| --- | --- |
| CA-001 Branch criada | PASS |
| CA-002 Base anterior preservada | PASS |
| CA-003 Regressão pendente da ENG-011 tratada | PASS |
| CA-004 Infraestrutura preservada | PASS |
| CA-005 Commits incrementais | PASS |
| CA-006 Workspace independente do Management | PASS |
| CA-007 Catálogo tipado | PASS |
| CA-008 Disponibilidade separada de autorização | PASS |
| CA-009 ApplicationShell reutilizado | PASS |
| CA-010 Registro de navegação compartilhado | PASS |
| CA-011 Ausência de módulos fictícios | PASS |
| CA-012 Sessão real | PASS |
| CA-013 Perfil real | PASS |
| CA-014 Organização real | PASS |
| CA-015 Unidade real | PASS |
| CA-016 Permissões efetivas | PASS |
| CA-017 OWNER validado | PASS |
| CA-018 MANAGER validado | PASS |
| CA-019 CASHIER validado | PASS |
| CA-020 KITCHEN validado | PASS |
| CA-021 Troca de contexto segura | PASS |
| CA-022 Respostas antigas descartadas | PASS |
| CA-023 Preferências revalidadas | PASS |
| CA-024 Revogação tratada | PASS |
| CA-025 Rotas protegidas | PASS |
| CA-026 Preview separado | PASS |
| CA-027 Nenhuma permissão ampliada | PASS |
| CA-028 Signature Hero | PASS |
| CA-029 Application Launcher | PASS |
| CA-030 ExperienceCards | PASS |
| CA-031 Estado indisponível | PASS |
| CA-032 Ações rápidas autorizadas | PASS |
| CA-033 Continuidade real | PASS |
| CA-034 OrganizationSwitcher integrado | PASS |
| CA-035 BusinessUnitSwitcher integrado | PASS |
| CA-036 ApplicationSwitcher integrado | PASS |
| CA-037 Command Palette integrada | PASS |
| CA-038 Minha conta acessível | PASS |
| CA-039 Configurações empresariais autorizadas | PASS |
| CA-040 Equipe e acessos autorizado | PASS |
| CA-041 Identidade preservada | PASS |
| CA-042 Design System reutilizado | PASS |
| CA-043 Poppins preservada | PASS |
| CA-044 Tema claro | PASS |
| CA-045 Tema escuro | PASS |
| CA-046 Motion compartilhado | PASS |
| CA-047 Reduced motion | PASS |
| CA-048 Responsividade | PASS |
| CA-049 Sem scroll horizontal global | PASS |
| CA-050 Acessibilidade verificada | PASS |
| CA-051 Creative QA | PASS |
| CA-052 Evidências reais | PASS |
| CA-053 Typecheck | PASS |
| CA-054 Lint | PASS |
| CA-055 Format check | PASS |
| CA-056 Tokens check | PASS |
| CA-057 OpenAPI | PASS |
| CA-058 Vitest integral | PASS |
| CA-059 Playwright integral | PASS |
| CA-060 E2E real com quatro papéis | PASS |
| CA-061 Build | PASS |
| CA-062 Storybook | PASS |
| CA-063 Performance registrada | PASS |
| CA-064 Contexto atualizado | PASS |
| CA-065 Roadmap atualizado | PASS |
| CA-066 Nenhum secret versionado | PASS |
| CA-067 Nenhuma publicação não autorizada | PASS |
| CA-068 Nenhum merge ou deploy | PASS |
| CA-069 Relatório produzido | PASS |
| CA-070 Próximo ciclo operacional preparado | PASS |

CA-021 e CA-022 se apoiam no provider já coberto pela suíte e no fato de o catálogo ser derivado do acesso atual. O ensaio ao vivo não trocou de empresa porque a sessão permaneceu na Casa Aurora. CA-024 não repetiu a suspensão ao vivo; o workspace cobre a lista vazia com preferência gravada, e a suspensão com sessão aberta continua a da ENG-011. CA-047 usa a classe compartilhada `brasea-rise-in`, desligada no CSS quando o movimento é reduzido. CA-050 é axe, não certificado WCAG. CA-052 inclui a captura sem organização como resposta interceptada, declarada acima. CA-070 nomeia a ENG-013 e não a implementa.

## Próxima missão

BRASEA-ENG-013 — Operations Service Foundation. Não foi iniciada.
