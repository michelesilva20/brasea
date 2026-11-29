# Estado atual — BRASEA

Atualizado em 29/11/2026. Missão em curso: BRASEA-ENG-004 (Platform Design System & Engineering Governance). Relatório: `docs/engineering/reports/BRASEA-ENG-004-RPT.md`. Relatórios anteriores: `docs/engineering/reports/BRASEA-ENG-002-R01-RPT.md` e `docs/engineering/reports/BRASEA-ENG-002-RPT.md`.

## Local e Git

- Workspace oficial: `C:\projetos\brasea`.
- Os caminhos `C:\projetos\dev\brasea` e `C:\projetos\dev\brasea-engineering-os` não são o workspace vigente.
- Remote privado: https://github.com/michelesilva20/brasea (`visibility=PRIVATE`, confirmado em ENG-001-FIX). Sem push/merge.
- Branch atual: `feat/eng-004-platform-design-system`, criada a partir de `feat/platform-layout` no commit `608b2db` (acesso alinhado à plataforma). Sem push/merge.

## Código e testes

- Frontend implementado (somente interface): `apps/web` (`/login`, `/forgot-password`, 404) e `packages/{ui,design-tokens,brand-assets}`.
- Não implementado: autenticação real, Keycloak, backend ou API (nem fictícia), sessão, rotas protegidas, landing, módulos de negócio, serviços Java.
- Layout da plataforma (29/11/2026, instrução explícita da proprietária, a partir dos mockups em `Downloads\mockups`): casca visual (menu lateral, barra superior) e tela "Visão geral" em `apps/web/src/experiences/workspace`, acessível apenas em `/preview/workspace`. **Somente interface, com dados de exemplo estáticos** (`data.ts`); sem ligação com o login, sem sessão, sem API; itens de menu e botões sem destino aparecem como `aria-disabled`. A proprietária aprovou este front para uso. Verificado com `typecheck`, `lint`, `format:check`, `tokens:check` e inspeção visual (claro/escuro). Sem testes unitários, E2E nem axe para esta tela, por pedido da proprietária.
- Execução em 29/11/2026, ao fim de ENG-004: `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros; `pnpm test` 129/129; `pnpm test:e2e` 64/64 (Chromium); `pnpm build` e `pnpm build-storybook` concluídos. Uma primeira passagem do e2e teve 2 falhas (logo ainda não decodificado e foto que mudava de lugar entre login e recuperação); a altura do cartão de acesso foi fixada e a leitura do logo passou a esperar o carregamento. A repetição completa ficou em 64/64.
- Design System (`packages/ui`): cartões, modal centralizado, confirmação, stepper, wizard, formulários adicionais, feedback, navegação, padrões de página, componentes de assinatura e primitives de movimento. A Visão geral passou a usar `MetricCard` e `SegmentedControl` com as mesmas classes visuais. Tipografia permanece Poppins. Sem Radix: o foco do modal foi implementado no próprio pacote.
- Cobertura percentual: não medida.

## Frontend

- Stack (versões instaladas): React 19.3.1, Vite 8.4.0, Tailwind CSS 4.3.5, React Router 8.5.3, React Hook Form 7.92.0, Zod 4.6.7, Motion 14.14.0, Lucide 1.83.0, Fontsource Poppins variável (OFL-1.1; instrução da proprietária em 29/11/2026), Vitest 5.1.2, Playwright 1.65.1, Storybook 10.6.9, ESLint 10.16.0, TypeScript 6.0.3. Node 24.16.0, pnpm 9.15.4.
- Tema claro/escuro/sistema; preferência em `localStorage['brasea.theme']` (nenhum outro dado persistido).
- O formulário valida e demonstra estados (processando, indisponível). **Não autentica, não envia credenciais, não envia e-mail.**
- Tokens: JSON oficiais → `packages/design-tokens` (gerador). **Tokens DERIVADOS pendentes de homologação** (borda de controle, foco, hover/active, desabilitado, alturas de botão/campo, largura do formulário). Ver `docs/engineering/design-system-foundation.md`.
- Bundle de produção: JS 562 kB (183 kB gzip), CSS 37 kB (9,5 kB gzip); o Vite avisa chunk > 500 kB (sem code-splitting ainda).
- Acesso alinhado à plataforma (29/11/2026, pedido da proprietária depois de aprovar o front): `/login`, `/forgot-password` e 404 usam o mesmo canvas e o mesmo cartão da Visão geral — marca e formulário à esquerda, fotografia com fade e pétalas à direita (no celular, a foto fica na base do cartão). A coluna do formulário continua em no máximo 480 px. Sem autenticação real.
- Área funcional redesenhada (29/11/2026, pedido da proprietária): campos suaves com rótulo flutuante, raio 16 px, foco em halo (sem retângulo offset), tipografia Poppins em peso médio, botão em cápsula. Sem laços; `prefers-reduced-motion` desliga transições de deslocamento.
- Fotografia: `assets/photography/authentication-gastronomic-editorial.webp` integrada. Autoria/licença do original PNG a confirmar (ver `assets/photography/README.md`).
- Revisão do Creative QA pela proprietária: em curso (capturas R01 em `docs/engineering/evidence/BRASEA-ENG-002-R01/`).

## Fundação

- Cinco ZIPs originais em `docs/source-packages`; SHA-256 em `docs/governance/package-import.json`.
- 50 arquivos originais extraídos sem alteração de bytes. Assets e JSON dos kits intactos.
- Starter (exemplo Java, teste, script, workflow) permanece só no ZIP.
- Regras Cursor 00–11 em `.cursor/rules/`. `scripts/verify-foundation.ps1`: `REQUIRED: PASS` (exit 0) em 29/11/2026.

## Tokens de marca

Paleta institucional inalterada. Carvão `#242321`: marca e superfície escura. `#191817`: canvas escuro semântico da aplicação.

## Documentos ainda não recuperados

Product Bible; PRD; registro integral das 63 decisões; detalhamento da fase AI / DEC-064; originais DOCX de várias bíblias (há extrações em `docs/reference/`). Lista em `docs/README.md`.

## Lacunas e limitações conhecidas

- Arquivos de fonte oficiais da marca ausentes (usada a variante OFL via npm).
- WCAG 2.2 AA é meta, sem declaração de conformidade; falta teste manual com leitores de tela e outros navegadores (somente Chromium testado).
- Regressão visual automatizada não implementada (capturas são evidência, não baseline).

## Ambiente

- Git 2.55.0. Windows. Java Temurin 25.0.4.1 LTS. Node 24.16.0. npm 11.13.0. pnpm 9.15.4. Docker 29.5.3. Compose v5.1.4. gh 2.96.0.
- Maven: ausente. Dependência futura de missões backend; não instalado.

## Próxima missão

Revisão visual (Creative QA) pela proprietária e homologação dos tokens derivados; em seguida, Identity Integration (Keycloak/OIDC via BFF, depende de Maven).
