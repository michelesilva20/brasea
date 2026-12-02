# BRASEA-ENG-005 — Relatório

**Status:** concluída localmente, com limitações registradas. Sem push, merge ou deploy.

## Base

- Branch de origem: `feat/eng-004-platform-design-system`.
- Commit-base: `f3fe1d7` (`docs(engineering): registrar o design system da plataforma`).
- Branch criada: `feat/eng-005-application-shell`.
- `git fetch origin` foi executado. `origin/main` permanece em `8ff0bd7`. A ENG-004 não está no remoto.
- Commits desta missão:
  - `be14faa` `feat(navigation): consolidar a casca navegavel da pre-visualizacao`
  - `0333502` `test(shell): cobrir navegacao, paleta e acessibilidade`
  - `dc80fce` `docs(engineering): registrar a execucao da ENG-005`
- Remote: `origin` `https://github.com/michelesilva20/brasea.git`. Nenhum push.

## URL verificada

`http://localhost:5173/preview/workspace`

O Vite já estava em execução nessa porta. As capturas saíram dele, depois que a casca estava carregada. A suíte Playwright sobe o próprio preview em `http://localhost:4173`.

## Arquitetura

A casca ficou em `apps/web/src/experiences/workspace`, no lugar do layout que já existia. Não foi criada uma árvore vazia para imitar o desenho indicativo da missão.

- `ApplicationShell` permanece montada entre as rotas `/preview` e renderiza `Outlet` com `Suspense`.
- `WorkspaceLayout` passou a ser um alias desse componente.
- O registro tipado está em `apps/web/src/shared/navigation/registry.ts`. Ele alimenta a sidebar, a trilha, a paleta e os títulos. Não é autorização.
- O contexto Forno 27 / Unidade Centro é uma fixture em `apps/web/src/shared/context/organization.ts`.
- A preferência expandida ou recolhida fica em `localStorage['brasea.sidebar']`.

A Visão geral aprovada não recebeu trilha nem barra extra. A trilha aparece nas páginas de módulo, que não faziam parte da composição aprovada.

## Rotas

Preservadas: `/`, `/login`, `/forgot-password`, `/preview/workspace` e o 404 do acesso.

Novas, todas de pré-visualização:

- `/preview`
- `/preview/management`
- `/preview/management/products`
- `/preview/management/inventory`
- `/preview/management/orders`
- `/preview/management/sales`
- `/preview/management/operations`
- `/preview/management/team`
- `/preview/management/finance`
- `/preview/management/reports`
- `/preview/management/settings`
- `/preview/bloom`

Só a Visão geral mostra o painel aprovado. As outras dizem que o módulo não está disponível. POS e Kitchen não têm rota: no seletor de experiências aparecem como indisponíveis, sem página fictícia.

## Navegação

- Sidebar expandida continua em 17,5 rem (280 px), a largura já aprovada.
- Recolhida em 4,75 rem (76 px), com o monograma oficial, ícones, nome acessível e dica no hover.
- Abaixo de `lg`, a sidebar fixa sai e o menu abre uma gaveta com foco preso e Escape.
- A topbar segue no fluxo da página, não sticky, para não mudar a área útil do painel.
- Busca: clique ou Ctrl+K / Cmd+K. Filtra só o registro local. Setas, Enter e Escape. O foco volta ao botão que abriu.
- Avisos são três fixtures nomeadas como exemplo. Marcar como lida não é gravado.
- O perfil de Helena Lima é demonstrativo. "Encerrar pré-visualização" volta a `/login` e o texto diz que não há sessão.
- O seletor de experiências fica nesse menu. Só Workspace tem a ação "Abrir".

## Componentes

Criados na aplicação: `ApplicationShell`, `CommandPalette`, `NotificationCenter`, `ProfileMenu`, `OrganizationSwitcher`, `ApplicationSwitcher`, `RouteBreadcrumb`, `AnchoredPanel`, `PreviewModulePage`.

Reutilizados de `@brasea/ui`: `Modal`, `Drawer`, `SearchInput`, `PageHeader`, `PageContainer`, `EmptyPageState`, `PageLoadingState`, `PageErrorState`, `Button`, `IconButton`, `Logo`, `ThemeToggle`.

Ajustados: `Modal` aceita foco inicial e não reinicia o efeito a cada tecla. `SearchInput` encaminha ref. `AuthLayout` envolve a troca de página em `Suspense`.

Não foi instalado Radix. O modal próprio segurou foco, Escape e retorno de foco nos testes.

## Motion

A largura da sidebar e o recuo do conteúdo usam 180 ms, o mesmo tempo já usado no hover. `prefers-reduced-motion` zera essa transição. O teste E2E leu `transitionDuration` `0s`. A troca de rota da plataforma não anima a página inteira. O acesso mantém a transição que já tinha.

## Responsividade

E2E sem scroll horizontal do documento em 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 390×844, 375×667 e 320×700. Capturas correspondentes estão na pasta de evidências. Em 320 px a busca fica no ícone e o conteúdo do painel empilha.

## Acessibilidade

Axe no Chromium, tags WCAG 2.x A/AA, na Visão geral clara e escura. Não houve violação nova depois de alinhar o nome acessível ao texto visível da busca, do perfil e da organização.

Permanecem violações de contraste nos selos do painel aprovado: `text-warning`, `text-success` e `text-info` no tema claro, e o selo `text-primary` sobre `bg-primary/10` no título de pedidos no tema escuro. Não foram recoloridos para não alterar a composição aprovada. O teste falha se surgir outro alvo ou outra regra.

Isso não é declaração de conformidade WCAG 2.2 AA. Não houve leitor de tela nem navegador além do Chromium.

## Performance

Medido com `pnpm build` no commit-base, antes das alterações, e de novo ao final.

| | Antes | Depois |
|---|---|---|
| JS de entrada | 599,78 kB (193,52 kB gzip) | 368,38 kB (117,45 kB gzip) |
| CSS | 74,11 kB (12,61 kB gzip) | 75,21 kB (12,82 kB gzip) |
| Aviso de chunk > 500 kB | sim | não |

Chunks relevantes depois: `auth` 117,39 kB (35,81 kB gzip), `AuthLayout` 59,44 kB (22,73 kB gzip), `ApplicationShell` 26,07 kB (8,12 kB gzip), `OverviewPage` 19,38 kB (5,95 kB gzip), `PreviewModulePage` 1,27 kB (0,71 kB gzip). O limite de aviso não foi alterado.

## Testes

| Comando | Resultado |
|---|---|
| `pnpm typecheck` | sem erros |
| `pnpm lint` | sem erros |
| `pnpm format:check` | sem erros |
| `pnpm tokens:check` | tokens atualizados |
| `pnpm test` | 142/142 |
| `pnpm test:e2e` | 69/69 no Chromium. A primeira passagem teve 2 falhas de axe (nome acessível e contraste). O nome foi corrigido. O contraste dos selos aprovados ficou registrado e excluído só nesses alvos. A repetição completa ficou em 69/69 |
| `pnpm build` | concluído, sem aviso de chunk acima de 500 kB |
| `pnpm build-storybook` | concluído, Storybook 10.6.9 |
| `scripts/verify-foundation.ps1` | REQUIRED PASS em 29/11/2026 |

## Storybook

Stories novas: `Patterns/Página` e `Plataforma/Casca` (sidebar expandida e recolhida, organização, experiências, avisos, perfil e busca). O build estático inclui esses arquivos. O servidor de desenvolvimento do Storybook não ficou aberto.

## Creative QA

A Visão geral clara em 1440×900 conserva logo, Forno 27, foto, cartões, gráfico e o cartão Bloom. A sidebar recolhida troca o wordmark pelo monograma e mantém o item ativo. A paleta, a gaveta mobile, a página de Produtos indisponível e os viewports pedidos foram capturados.

Comparação visual: inspeção das capturas, não um diff de pixel. A entrada da ENG-004 (`before-workspace.png`) é a referência anterior. Não houve baseline automatizada nova.

## Evidências

`docs/engineering/evidence/BRASEA-ENG-005/`

Inclui o painel antes da mudança, claro e escuro, sidebar nos dois estados, notebook, tablet, desktop 1920, mobile 390, 375 e 320, gaveta, paleta, avisos, perfil e módulo indisponível.

## Quality gate

| Critério | Resultado |
|---|---|
| CA-001 a CA-007 arquitetura e rotas | PASS |
| CA-008 a CA-019 navegação, busca, avisos, perfil, contexto e experiências | PASS |
| CA-020 a CA-026 design system, modal, motion e temas | PASS |
| CA-027 a CA-030 viewports e ausência de scroll horizontal | PASS |
| CA-031 acessibilidade verificada | PASS, com contraste residual dos selos aprovados e sem declaração de conformidade |
| CA-032 a CA-040 bundle, testes, Storybook e evidências | PASS |
| CA-041 a CA-047 commits, contexto, roadmap, ausência de credencial, de autenticação fictícia e de push | PASS |

Nenhum critério ficou FAIL, BLOCKED ou NOT APPLICABLE.

## Decisões

- A casca evoluiu o layout existente em vez de mudar arquivos de pasta só para espelhar a árvore sugerida.
- A Visão geral não ganhou trilha, para a composição aprovada permanecer.
- A topbar não ficou sticky.
- A troca de rota da plataforma não anima o conteúdo inteiro.
- POS e Kitchen não têm página. Management e Bloom têm só o aviso de indisponibilidade.
- O contraste dos selos do painel não foi recalibrado.

## Bloqueios e pendências

- Licença da fotografia gastronômica continua sem comprovação. Isso bloqueia publicação comercial e não bloqueou o desenvolvimento local. O PNG solto em `assets/photography` não foi versionado.
- Tokens derivados seguem sem homologação. Os JSON oficiais não foram editados.
- A tipografia da interface é Poppins, por instrução da proprietária. O kit histórico continua Plus Jakarta Sans.
- Sem leitor de tela e sem navegador além do Chromium.
- Sem push, merge ou deploy.

## Próxima missão

BRASEA-ENG-006 — Local Infrastructure & Backend Foundation. Não foi iniciada.
