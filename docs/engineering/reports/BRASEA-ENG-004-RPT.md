# BRASEA-ENG-004 — Relatório

**Status:** concluída localmente, com limitações registradas. Sem push, merge ou deploy.

## Base

- Branch de origem: `feat/platform-layout`.
- Commit-base: `608b2db` (`refactor(auth): alinhar o acesso a linguagem visual da plataforma`). Esse commit é o checkpoint do acesso alinhado à plataforma e estava pendente antes desta missão.
- Branch de desenvolvimento: `feat/eng-004-platform-design-system`.
- Commits desta missão:
  - `41b85e9` `refactor(tokens): publicar aliases de movimento, icone e modal`
  - `d1fd22e` `feat(ui): consolidar componentes reutilizaveis da plataforma`
  - o commit de documentação que inclui este relatório
- Remote: `origin` `https://github.com/michelesilva20/brasea.git`. Nenhum push.

## O que foi preservado

- Paleta institucional e canvases (`#FAF7F1`, `#191817`, superfície escura `#242321`).
- Logotipo e assets oficiais, sem redesenho.
- Tipografia Poppins na interface. O kit oficial continua com Plus Jakarta Sans e não foi alterado. A linha da missão que pedia Plus Jakarta Sans não foi aplicada, porque a proprietária já havia definido Poppins e as telas aprovadas usam essa fonte.
- Login, recuperação e 404. A única alteração de layout no acesso foi fixar a altura do cartão em telas largas (`42rem`), para a fotografia não mudar de lugar quando o formulário fica mais curto.
- Dashboard aprovado. `.ws-card` e `.ws-kpi-hero` passaram a compartilhar a regra de `.brasea-card` e `.brasea-card-signature`, com as mesmas declarações. Os indicadores usam `MetricCard` e o seletor do gráfico usa `SegmentedControl`, com as mesmas classes de antes.
- Hover de botão permanece em 180 ms. O token `micro` do kit (150 ms) foi publicado como alias, sem substituir o hover já usado na interface.

## Componentes

Preservados e reexportados: `Button`, `IconButton`, `Input`, `PasswordInput`, `FormField`, `Checkbox`, `Alert`, `Spinner`, `Logo`, `ThemeToggle`, `Heading`, `Text`, `ThemeProvider`.

Criados em `packages/ui`: `ButtonGroup`, `SegmentedControl`, `Textarea`, `Select`, `Switch`, `SearchInput`, `Card`, `CardHeader`, `CardContent`, `CardFooter`, `SectionCard`, `MetricCard`, `Badge`, `StatusBadge`, `Skeleton`, `EmptyState`, `ErrorState`, `ToastProvider`, `SidebarItem`, `Breadcrumb`, `Tabs`, `Pagination`, `Modal`, `ConfirmDialog`, `Drawer`, `Tooltip`, `Popover`, `Stepper`, `ProgressIndicator`, `Wizard`, `SignatureMetric`, `StockPulse`, `OperationalTicket`, `BloomSurface`, `InsightCard`, `PageHeader`, `PageContainer`, `SectionHeader`, `FilterBar`, `ActionBar`, `ContentGrid`, `DataTable`, `EmptyPageState`, `PageLoadingState`, `PageErrorState`, e as primitives de movimento (`MotionReveal`, `Stagger`, `Expand`, `Collapse`, `Slide`, `Fade`, `CountUp`, `ChartReveal`, `MicroFeedback`, `BloomMotion`).

Não foi adicionada a biblioteca Radix. Modal, gaveta, switch e popover cumprem foco, Escape e nomes acessíveis no próprio pacote.

## Tokens

Gerados em `packages/design-tokens`, sem editar os JSON oficiais. Novos aliases: durações `micro`, `dropdown`, `modal`, `drawer` (300 ms), `enter` (350 ms), `chart` (500 ms) e `brand` (600 ms); ícones 16/20/24/32; larguras de modal 400/560/760/960. Os valores de drawer, enter, chart e brand estão marcados como derivados e aguardam homologação, como os demais tokens derivados de ENG-002.

## Storybook

Build concluído: `pnpm build-storybook` (Storybook 10.6.9), saída em `packages/ui/storybook-static`. Catálogo com Foundations, Surfaces, Overlays, Workflows e Operational, além das stories anteriores de Actions, Forms e Feedback.

Comando local: `pnpm storybook` (porta 6006). Nesta execução o servidor de desenvolvimento do Storybook não ficou aberto; o build estático foi o que foi verificado.

Aplicação local já em execução: `http://localhost:5173` (`/login` e `/preview/workspace`).

## Testes executados

| Comando | Resultado |
|---|---|
| `pnpm typecheck` | sem erros |
| `pnpm lint` | sem erros |
| `pnpm format:check` | sem erros |
| `pnpm tokens:check` | tokens atualizados |
| `pnpm test` | 129/129 |
| `pnpm build` | concluído. JS 599,74 kB (193,50 kB gzip), CSS 74,05 kB (12,59 kB gzip). Aviso de chunk acima de 500 kB |
| `pnpm build-storybook` | concluído |
| `pnpm test:e2e` | 64/64 no Chromium, na repetição |

A primeira `pnpm test:e2e` desta missão terminou 62/64. Falharam a leitura imediata do logo (ainda sem `naturalWidth`) e a estabilidade da foto entre login e recuperação (22 px). A altura do cartão foi fixada e o teste do logo passou a esperar o carregamento. A suíte completa seguinte passou 64/64.

Cobertura de modal (foco, Escape, retorno de foco), wizard (validação, valor preservado ao voltar, confirmação única) e `MetricCard` está em `packages/ui/src/components/platform.test.tsx`. Axe do acesso permanece na suíte e2e. O dashboard não teve axe novo nesta missão.

## Evidência visual

- Antes: `docs/engineering/evidence/BRASEA-ENG-004/before-workspace.png`
- Depois: `docs/engineering/evidence/BRASEA-ENG-004/after-workspace.png`

Não houve diff pixel a pixel automatizado. A comparação foi estrutural (mesmos textos, regiões e controles) mais a suíte de autenticação.

## Quality Gate

| Critério | Resultado |
|---|---|
| CA-001 Implementação atual preservada | PASS |
| CA-002 Branch específica | PASS |
| CA-003 Checkpoint do trabalho anterior | PASS (`608b2db`) |
| CA-004 Tokens compartilhados | PASS |
| CA-005 Componentes inventariados | PASS |
| CA-006 Duplicações relevantes | PASS para o cartão. Estilos exclusivos da pré-visualização (`ws-lift`, navegação, gráfico) continuam na experiência |
| CA-007 Cards padronizados | PASS |
| CA-008 Modal centralizado | PASS |
| CA-009 ConfirmDialog | PASS |
| CA-010 Stepper | PASS |
| CA-011 Wizard | PASS |
| CA-012 Formulários padronizados | PASS. Login mantém o campo flutuante já aprovado |
| CA-013 Motion tokens | PASS, sem trocar o hover de 180 ms |
| CA-014 Iconografia | PASS |
| CA-015 Temas | PASS |
| CA-016 Storybook | PASS (build) |
| CA-017 Loading, erro e vazio | PASS |
| CA-018 Acessibilidade | PASS no acesso (axe + foco do modal). Sem axe novo no dashboard |
| CA-019 Responsividade | PASS no acesso (viewports da suíte). Dashboard conferido em 1440 px |
| CA-020 Regressão visual | PASS com a ressalva de não haver diff automatizado |
| CA-021 Build | PASS |
| CA-022 Testes | PASS (129 unitários, 64 e2e na repetição) |
| CA-023 Regras Git | PASS |
| CA-024 Commits incrementais | PASS, listados abaixo após o registro |
| CA-025 Contexto | PASS |
| CA-026 Roadmap | PASS |
| CA-027 Credenciais | PASS. Nenhum segredo adicionado |
| CA-028 Merge ou deploy | PASS. Não realizados |
| CA-029 Relatório | PASS |

## Regras

- `AGENTS.md`: fluxo de missão com commits incrementais, sem push automático.
- `.cursor/rules/11-git-workflow.mdc`: mesma regra, com os prefixos `ci/` e `release/`.
- `.cursor/rules/12-design-system.mdc`: reutilizar a biblioteca, não redefinir a identidade, Poppins, Lucide e movimento compartilhado.

## Limitações

- Dados da Visão geral continuam de exemplo. Nenhum módulo de negócio, autenticação real ou persistência de produto foi implementado.
- O wizard de cadastro de produto existe só no Storybook e nos testes.
- Tokens derivados novos aguardam homologação.
- A foto gastronômica segue com autoria/licença por confirmar. O PNG solto em `assets/photography` não entrou em commit.
- Chunk de produção acima de 500 kB, sem code-splitting.

## Próxima missão

ENG-005 — Global Navigation & Application Shell. Não iniciada.

## Comandos locais

```powershell
pnpm dev
pnpm storybook
pnpm typecheck
pnpm lint
pnpm test
pnpm test:e2e
pnpm build
pnpm build-storybook
```
