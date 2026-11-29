# BRASEA — Authentication Experience Implementation Report

Missão: BRASEA-ENG-002 · Referência criativa: BRASEA-CRE-001 (THE ART OF OPERATING) · Data: 29/11/2026

## A. Resumo executivo

Foi implementada, em `apps/web`, a experiência visual de **login** (`/login`) e **recuperação de acesso** (`/forgot-password`), com 404 simples e redirecionamento `/` → `/login`, sobre um workspace pnpm com `packages/design-tokens`, `packages/brand-assets` e `packages/ui` (Design System inicial, 11 componentes, Storybook).

É **somente interface**: não há autenticação real, Keycloak, backend ou API (nem fictícia), usuários/senhas fixos, sessão ou rotas protegidas. O formulário valida e demonstra estados (processando e "integração em preparação"); nunca simula sucesso de login nem de envio de e-mail.

Resultados executados nesta data: typecheck, lint, format, `tokens:check`, build e build do Storybook sem erros; Vitest 124/124; Playwright 55/55 (Chromium). Capturas reais em `docs/engineering/evidence/BRASEA-ENG-002/`. A avaliação visual foi feita pelo agente; **a revisão de Creative QA pela proprietária está pendente**, assim como a homologação dos tokens derivados.

## B. Ambiente

| Item | Versão |
| --- | --- |
| Sistema | Windows 10.0.26300, PowerShell |
| Node.js / pnpm / npm | 24.16.0 / 9.15.4 / 11.13.0 |
| React / React DOM | 19.3.1 |
| TypeScript | 6.0.3 (fixado em `^6.0.3`: o typescript-eslint 8.74 não suporta 7.x) |
| Vite / @vitejs/plugin-react | 8.4.0 / 6.x |
| Tailwind CSS | 4.3.5 (`@tailwindcss/vite`) |
| React Router | 8.5.3 |
| React Hook Form / Zod / resolvers | 7.92.0 / 4.6.7 / 7.0.9 |
| Motion | 14.14.0 |
| Lucide React | 1.83.0 |
| Fonte | `@fontsource-variable/plus-jakarta-sans` 5.3.0 (OFL-1.1 segundo o `package.json` do pacote) |
| Vitest / Testing Library / jsdom | 5.1.2 / react 16.3.3, user-event 14.6.13 / 31.x |
| Playwright / axe-core playwright | 1.65.1 / 4.14.1 |
| Storybook | 10.6.9 (`@storybook/react-vite`, addon-docs, addon-a11y) |
| ESLint / typescript-eslint / jsx-a11y / react-hooks | 10.16.0 / 8.74.0 / 6.10.2 / 7.1.1 |

Versões lidas de `pnpm list -r --depth 0` e dos `package.json`; nenhuma foi presumida. Nenhuma ferramenta foi instalada globalmente (somente dependências locais do projeto). `eslint-plugin-jsx-a11y` declara peer até ESLint 9; foi adicionada a regra `pnpm.peerDependencyRules.allowedVersions` no `package.json` raiz. O lint executou sem erros, mas a compatibilidade formal não é declarada pelo plugin.

## C. Arquitetura frontend

```
apps/web/                         @brasea/web (Vite)
  index.html                      script inline anti-flash (lê só brasea.theme)
  src/main.tsx, app/              App, providers, rotas, CSS global
  src/experiences/authentication/ feature (DEC-059)
    components/                   AuthLayout, EditorialPanel, LoginForm, ForgotPasswordForm, Reveal, graphics/
    pages/                        LoginPage, ForgotPasswordPage, NotFoundPage
    schemas/                      Zod (login, recuperação)
    hooks/                        título, foco no h1, atraso demonstrativo
    styles/editorial.css          laços contínuos pausáveis
  e2e/                            Playwright (auth.spec.ts, creative-qa.spec.ts)
packages/design-tokens/           gerador + tokens.css + tokens.generated.ts
packages/brand-assets/            importa assets/brand/* sem copiar
packages/ui/                      componentes, tema, Storybook
```

Pacotes TypeScript consumidos pelo código-fonte (sem build próprio). Formulários: RHF + Zod; sem estado remoto (TanStack Query) nem Zustand, por não haver necessidade nesta etapa.

## D. Design System

Documentado em `docs/engineering/design-system-foundation.md`. Três camadas (primitive, semantic, component) geradas dos JSON oficiais por `pnpm tokens:generate`. Carvão `#242321` preservado como marca/superfície escura e `#191817` como canvas escuro semântico. **Tokens derivados (borda de controle, foco, hover/active do primário, desabilitado, editorial, alturas de 52 px, largura de 400 px) aguardam homologação.**

Componentes: Button (primary/secondary/outline/ghost/destructive; loading e disabled), IconButton, Input, PasswordInput, FormField, Checkbox, Typography (`Heading`, `Text`), Logo, ThemeToggle, Spinner, Alert (info/success/warning/error).

## E. Creative Implementation

- Dois universos numa grade 55/45: painel editorial (Brasa no claro, Carvão no escuro) e painel funcional sobre o canvas do tema.
- Conteúdo fixo conforme a missão (wordmark, "THE FOOD SERVICE OS", "THE ART OF OPERATING", headline em três linhas com "grande operação." em destaque, complemento, rodapé "Um produto EMILABS").
- Logo oficial (`monoClaro` sobre Brasa; `negativo` sobre Carvão; `principal` no canvas claro), sem alteração.
- Composição "Kinetic Geometry" com a geometria **verbatim** dos SVGs oficiais: Rhythm (curvas), Signals (anéis), Bloom (quatro pétalas, protagonista), Tiles e Layers. Não há gradientes, partículas, WebGL nem chamas.
- Motion: entrada escalonada (50–90 ms), transição de rota 280 ms, laços CSS contínuos com botão **Pausar/Retomar animação**, desativados em `prefers-reduced-motion`.
- Ajustes feitos após inspeção visual: Bloom cobria a headline e o botão (composição reposicionada ao canto superior direito, texto ancorado na base); Layers poluía a área do texto (movido abaixo do Bloom, oculto em telas < 640 px); cabeçalho do painel quebrado em duas linhas no mobile para não colidir com a arte.

## F. Funcionalidades

Implementadas e testadas: redirecionamento `/` → `/login`; 404; validação (mensagens oficiais "Informe seu e-mail", "Informe um e-mail válido", "Informe sua senha"); alternância de visibilidade da senha; link para recuperação e retorno; estado de processamento (700 ms demonstrativo) seguido de alerta de indisponibilidade; limpeza do campo de senha após a tentativa; tema claro/escuro/sistema persistido; pausa da animação; foco movido para o h1 em navegações; título da página por rota.

Não implementadas (fora de escopo): autenticação, sessão, rotas protegidas, envio de e-mail, "lembrar de mim", MFA, landing, Workspace.

## G. Responsividade

Verificado por Playwright (`/login` e `/forgot-password`): 1920×1080, 1440×900, 1366×768, 1024×768, 768×1024, 390×844, 375×667 e 320×640, com `scrollWidth ≤ clientWidth` e botão principal ≥ 44 px de altura (16 testes: 2 rotas × 8 resoluções). Layout de duas colunas a partir de 1024 px; empilhado abaixo disso.

## H. Acessibilidade

Meta WCAG 2.2 AA; **conformidade não declarada**.

Verificado: label/ids associados, `aria-invalid`/`aria-describedby`, erros em região `aria-live="polite"` com ícone + texto, botão de senha com `aria-pressed`, link de salto, ordem de tabulação, foco visível, alvos ≥ 44 px, `reduced motion`; axe-core (tags wcag2a/aa, 21a/aa, 22aa) sem violações em `/login` e `/forgot-password` (claro e escuro) e no estado de erro; contraste dos tokens calculado em teste (texto ≥ 4,5:1, componentes ≥ 3:1, painel editorial) nos dois temas.

Limitações: sem teste manual com leitores de tela; somente Chromium; axe detecta apenas parte dos critérios; contraste do texto sobre a arte do painel editorial não é medido pixel a pixel (a arte fica fora da área de texto nas capturas).

## I. Testes

| Comando | Resultado (29/11/2026) |
| --- | --- |
| `pnpm typecheck` (`tsc --noEmit`) | sem erros |
| `pnpm lint` (`eslint .`) | sem erros |
| `pnpm format:check` | todos os arquivos conformes |
| `pnpm tokens:check` | "Tokens atualizados." |
| `pnpm test` (Vitest) | 9 arquivos, **124 testes passaram** |
| `pnpm test:e2e` (Playwright, Chromium) | **55 passaram** (38 funcionais/axe + 17 capturas) |
| `pnpm build` | concluído; JS 562,29 kB (182,91 kB gzip), CSS 36,98 kB; aviso de chunk > 500 kB |
| `pnpm build-storybook` | concluído; história do campo com erro (tema escuro) verificada visualmente no `storybook dev` |
| `powershell scripts/verify-foundation.ps1` | `REQUIRED: PASS`, exit 0 (Maven ausente, esperado) |

Cenários Playwright mínimos da missão (1–15) cobertos em `apps/web/e2e/auth.spec.ts`, incluindo o 15 (nenhuma requisição externa, nenhuma requisição não-GET, nenhuma credencial em URL, corpo, armazenamento, cookies ou console; senha limpa após o envio). Vitest cobre: Button, Input, PasswordInput, FormField, Checkbox, IconButton, Alert, Spinner, Logo, ThemeProvider/ThemeToggle, schemas, fluxos de login/recuperação (com ausência de fetch/XHR/beacon), geometria × SVGs oficiais, tokens (fidelidade, frescor e contraste) e `index.html`.

Não medido: cobertura percentual; regressão visual automatizada; outros navegadores.

## J. Creative QA

Capturas (17) em `docs/engineering/evidence/BRASEA-ENG-002/`:

- Desktop claro: `desktop-light-1440x900.png`, `desktop-wide-light-1920x1080.png`, `notebook-light-1366x768.png`.
- Desktop escuro: `desktop-dark-1440x900.png`.
- Tablet claro: `tablet-landscape-light-1024x768.png`, `tablet-portrait-light-768x1024.png`.
- Mobile claro/escuro: `mobile-light-390x844.png`, `mobile-light-375x667.png`, `mobile-light-320x640.png`, `mobile-dark-390x844.png`.
- Recuperação: `forgot-desktop-light-1440x900.png`, `forgot-mobile-dark-390x844.png`, `forgot-unavailable-desktop-light-1440x900.png`.
- Validação: `validation-desktop-light-1440x900.png`, `validation-mobile-dark-390x844.png`.
- Foco: `focus-desktop-light-1440x900.png`, `focus-input-desktop-dark-1440x900.png`.

Nenhuma captura contém credenciais (apenas e-mails de exemplo). Inspeção visual feita pelo agente em 1440×900 claro/escuro, 1024×768, 768×1024 e 320×640 (as demais foram geradas e testadas por layout, não revisadas uma a uma). Problemas encontrados e corrigidos: ver seção E. Observações abertas para a revisão da proprietária: o Bloom é recortado pela borda do painel por escolha de composição; a transição de tema e a coreografia de entrada só podem ser julgadas em movimento (não aparecem nas capturas).

## K. Execução local

```powershell
cd C:\projetos\brasea
pnpm install
pnpm dev                 # http://localhost:5173/login (Ctrl+C encerra)
pnpm build; pnpm preview # http://localhost:4173
pnpm typecheck; pnpm lint; pnpm test
pnpm exec playwright install chromium   # uma vez, se o navegador não existir
pnpm test:e2e
pnpm storybook           # http://localhost:6006
pnpm build-storybook
pnpm tokens:generate; pnpm tokens:check
```

O servidor de desenvolvimento foi confirmado em `http://localhost:5173/login` (HTTP 200, `<title>BRASEA</title>`, processo Vite de `apps/web`).

## L. Git

Branch `feat/authentication-experience`, criada a partir de `chore/engineering-foundation` (`c16dc7e`). Sem push, merge ou deploy.

| Commit | Mensagem |
| --- | --- |
| `38e7dda` | chore(frontend): initialize frontend workspace |
| `ef62682` | feat(design-system): implement BRASEA foundation tokens |
| `14327fe` | feat(ui): add authentication components |
| `eb609d3` | feat(auth): implement authentication and recovery experience |
| `7522b7f` | test(auth): validate authentication interfaces |
| `a2424f4` | feat(ui): add Storybook stories |
| `686108b` | fix(design-system): normalize line endings when checking generated tokens |
| este commit (`git log -1 -- docs/engineering/reports/BRASEA-ENG-002-RPT.md`) | docs(engineering): update implementation state |

Diff de `c16dc7e` até `686108b`: 75 arquivos, +9.786/−3. Nenhuma alteração em `assets/` nem em `docs/source-packages/`. Busca por segredos (chaves, tokens, senhas) no código novo: somente valores sintéticos de teste.

## M. Quality Gate

| CA | Resultado | Evidência |
| --- | --- | --- |
| CA-001 | PASS | `pnpm dev` e `pnpm build` executam |
| CA-002 | PASS | `pnpm typecheck` sem erros (strict) |
| CA-003 | PASS | Vite 8.4.0; build e dev funcionais |
| CA-004 | PASS | `pnpm install`; filtros `--filter @brasea/*` |
| CA-005 | PASS | Instalação e execuções sem erros; ressalva do peer do jsx-a11y (seção B) |
| CA-006 | PASS | `pnpm build` |
| CA-007 | PASS | `pnpm typecheck` |
| CA-008 | PASS | `pnpm lint` |
| CA-009 | PASS | `pnpm tokens:check` e testes de tokens |
| CA-010 | PASS | Teste de paleta; JSON dos kits sem alteração |
| CA-011 | PASS | Teste do Logo e cenário e2e 2 (imagem carregada) |
| CA-012 | PASS | `git diff c16dc7e HEAD -- assets docs/source-packages` vazio |
| CA-013 | PASS | Plus Jakarta Sans via Fontsource (OFL-1.1); limitação: arquivos oficiais ausentes (seção D) |
| CA-014 | PASS | 11 componentes em `packages/ui` com testes e histórias |
| CA-015 | PASS | Cenário e2e 7; testes do ThemeProvider |
| CA-016 | PASS | Idem; capturas escuras |
| CA-017 | PASS | e2e 8/8b; storage = só `brasea.theme` |
| CA-018 | PASS | Testes e e2e de `/login`; capturas |
| CA-019 | PASS | Testes e e2e de `/forgot-password`; capturas |
| CA-020 | PASS | Schemas, Vitest e e2e 4/5 |
| CA-021 | PASS | Vitest e e2e 6 |
| CA-022 | PASS | Default, focus, disabled, loading e erro testados; hover/active implementados em CSS sem teste automatizado |
| CA-023 | PASS | Entrada, transição de rota, laços pausáveis; teste de pausa |
| CA-024 | PASS | e2e "Movimento reduzido" (animações `none`, conteúdo visível) |
| CA-025 | PASS | 1920/1440/1366 testados e capturados |
| CA-026 | PASS | 1024/768 testados e capturados |
| CA-027 | PASS | 390/375/320 testados e capturados |
| CA-028 | PASS | 16 testes de overflow horizontal |
| CA-029 | PASS | e2e 11/11b (ordem, foco visível, Enter) |
| CA-030 | PASS | Contraste dos tokens (teste) e axe; ver limitações da seção H |
| CA-031 | PASS | Schemas, tokens, geometria, HTML: Vitest 124/124 |
| CA-032 | PASS | Componentes e fluxos: Vitest |
| CA-033 | PASS | Playwright 55/55 |
| CA-034 | PASS | `build-storybook` concluído; verificação visual de uma história |
| CA-035 | PASS | Inspeção do agente; revisão da proprietária pendente (seção J) |
| CA-036 | PASS | 17 PNG em `docs/engineering/evidence/BRASEA-ENG-002/` |
| CA-037 | PASS | e2e 15 e Vitest: nada persistido além de `brasea.theme`; senha limpa |
| CA-038 | PASS | Estados rotulados como "em preparação"/"indisponível"; sem sessão ou sucesso simulado |
| CA-039 | PASS | Paleta, logo e geometria oficiais; julgamento estético sujeito à proprietária |
| CA-040 | PASS | README, CURRENT_STATE, ROADMAP, AGENTS, regras 00/04, docs do design system, READMEs de pacotes |
| CA-041 | PASS | `git diff --stat` e revisão antes dos commits; busca de segredos |
| CA-042 | PASS | Seção L |
| CA-043 | PASS | `http://localhost:5173/login` respondeu 200 com a aplicação |
| CA-044 | PASS | Seção K e README |

## N. Limitações

- Somente interface; nenhuma autenticação, sessão ou e-mail reais.
- Tokens derivados e a variante OFL da fonte aguardam homologação; arquivos oficiais da fonte ausentes.
- Bundle de 562 kB sem code-splitting; `LazyMotion` já aplicado (−52 kB).
- WCAG: sem teste manual com tecnologias assistivas; apenas Chromium; sem regressão visual automatizada nem medição de cobertura.
- `eslint-plugin-jsx-a11y` com ESLint 10 depende de override de peer.
- Hover/active sem teste automatizado.
- Documentos não recuperados (Product Bible, PRD, 63 decisões, fase AI) não foram usados.
- O roadmap anterior previa "ENG-003 Authentication Experience"; esta missão absorveu esse escopo (ajuste registrado em `ROADMAP.md`).

## O. Próxima missão

1. Revisão de Creative QA pela proprietária e homologação dos tokens derivados (eventual refinamento visual).
2. Identity Integration (Keycloak/OIDC com PKCE via BFF) — requer Maven e definição do backend; nenhum endpoint próprio receberá senha.

## P. Status

**COMPLETED WITH LIMITATIONS**
