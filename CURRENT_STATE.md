# Estado atual — BRASEA

Atualizado em 29/11/2026. Missão concluída localmente: BRASEA-ENG-007 (Spring Cloud Gateway & Backend for Frontend). Relatório: `docs/engineering/reports/BRASEA-ENG-007-RPT.md`. A ENG-006 permanece concluída: `docs/engineering/reports/BRASEA-ENG-006-RPT.md`.

## Local e Git

- Workspace oficial: `C:\projetos\brasea`.
- Os caminhos `C:\projetos\dev\brasea` e `C:\projetos\dev\brasea-engineering-os` não são o workspace vigente.
- Remote privado: https://github.com/michelesilva20/brasea (`visibility=PRIVATE`, confirmado em ENG-001-FIX). Sem push/merge.
- Branch atual: `feat/eng-007-gateway-bff`, criada a partir de `feat/eng-006-backend-foundation` no commit `a2af9c8`. Sem push/merge. `origin/main` permanece em `8ff0bd7`.

## Código e testes

- Frontend implementado (somente interface): `apps/web` (`/login`, `/forgot-password`, 404) e `packages/{ui,design-tokens,brand-assets}`.
- Não implementado: autenticação real, realm Keycloak, sessão, login, rotas protegidas, landing, módulos de negócio e API de negócio. O `identity-service` e o `gateway` existem como fundação técnica. O gateway não guarda sessão.
- Layout da plataforma (29/11/2026, instrução explícita da proprietária): casca e Visão geral aprovadas. A ENG-005 tornou essa casca navegável em `/preview`, sem transformar os módulos em produto. A Visão geral continua em `/preview/workspace`, com os mesmos dados de exemplo. Os demais destinos (`/preview/management`, produtos, estoque, pedidos, vendas, operação, equipe, financeiro, relatórios, configurações e `/preview/bloom`) abrem uma página que declara o módulo indisponível. Não há sessão, API, rota protegida nem autorização no frontend.
- Preferência visual da sidebar em `localStorage['brasea.sidebar']` (`expanded` ou `collapsed`). Não guarda pessoa, sessão ou permissão. Avisos marcados como lidos existem só na memória da tela.
- Execução em 29/11/2026, ao fim de ENG-004: `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros; `pnpm test` 129/129; `pnpm test:e2e` 64/64 (Chromium); `pnpm build` e `pnpm build-storybook` concluídos. Uma primeira passagem do e2e teve 2 falhas (logo ainda não decodificado e foto que mudava de lugar entre login e recuperação); a altura do cartão de acesso foi fixada e a leitura do logo passou a esperar o carregamento. A repetição completa ficou em 64/64.
- Design System (`packages/ui`): cartões, modal centralizado, confirmação, stepper, wizard, formulários adicionais, feedback, navegação, padrões de página, componentes de assinatura e primitives de movimento. A Visão geral passou a usar `MetricCard` e `SegmentedControl` com as mesmas classes visuais. Tipografia permanece Poppins. Sem Radix: o foco do modal foi implementado no próprio pacote.
- Cobertura percentual: não medida.

## Frontend

- Stack (versões instaladas): React 19.3.1, Vite 8.4.0, Tailwind CSS 4.3.5, React Router 8.5.3, React Hook Form 7.92.0, Zod 4.6.7, Motion 14.14.0, Lucide 1.83.0, Fontsource Poppins variável (OFL-1.1; instrução da proprietária em 29/11/2026), Vitest 5.1.2, Playwright 1.65.1, Storybook 10.6.9, ESLint 10.16.0, TypeScript 6.0.3. Node 24.16.0, pnpm 9.15.4.
- Tema claro/escuro/sistema; preferência em `localStorage['brasea.theme']`. A única outra chave de interface é `brasea.sidebar`.
- O formulário valida e demonstra estados (processando, indisponível). **Não autentica, não envia credenciais, não envia e-mail.**
- Tokens: JSON oficiais → `packages/design-tokens` (gerador). **Tokens DERIVADOS pendentes de homologação** (borda de controle, foco, hover/active, desabilitado, alturas de botão/campo, largura do formulário). Ver `docs/engineering/design-system-foundation.md`.
- Bundle de produção após a ENG-005 (`pnpm build`, Vite 8.4.0): entrada `index` 368,38 kB (117,45 kB gzip). CSS 75,21 kB (12,82 kB gzip). Antes desta missão, no mesmo commit-base, o JS único era 599,78 kB (193,52 kB gzip) e o Vite avisava chunk acima de 500 kB. O aviso não aparece mais. O limite de aviso não foi elevado. Gráficos e páginas de acesso carregam em chunks separados.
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
- Axe da Visão geral, claro e escuro, ainda aponta contraste nos selos já aprovados do painel (aviso, sucesso, info e a meta de pedidos no tema escuro). A ENG-005 não reestilizou esses selos. Qualquer outra regra A/AA detectada nessa tela faz o teste falhar.
- Regressão visual automatizada não implementada (capturas são evidência, não baseline).

## Ambiente

- Git 2.55.0. Windows. Java Temurin 25.0.4.1 LTS. Node 24.16.0. npm 11.13.0. pnpm 9.15.4. Docker 29.5.3. Compose v5.1.4. gh 2.96.0.
- Maven global: ausente. Maven Wrapper 3.10.2 em `services/identity-service` e `services/gateway`.

## Execução ENG-005

`pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros. `pnpm test` 142/142. `pnpm test:e2e` 69/69 no Chromium, na repetição completa depois do ajuste de nome acessível. `pnpm build` e `pnpm build-storybook` concluídos. `scripts/verify-foundation.ps1`: REQUIRED PASS em 29/11/2026. URL local usada nas capturas: `http://localhost:5173/preview/workspace`.

## Execução ENG-006

Fundação local concluída em 29/11/2026. Java Temurin 25.0.4.1, Spring Boot 4.2.0, Maven Wrapper 3.10.2, PostgreSQL 18.7 em `127.0.0.1:5438`, Kafka 4.4.0 em `127.0.0.1:9092`, Keycloak 26.8.2 em `http://127.0.0.1:8180` (`start-dev`) e health em `http://127.0.0.1:9190/health/ready`. O identity-service subiu em `http://127.0.0.1:8081`, aplicou a migration `V1__identity_schema` e respondeu health, liveness e readiness. A segunda subida encontrou o schema em dia. `.\mvnw.cmd -B verify`: 2 testes, BUILD SUCCESS. Não há API de negócio, realm da BRASEA nem autenticação. pgvector não foi habilitado. Spring Cloud e Spring AI não foram selecionados. Push não autorizado. O workflow `.github/workflows/backend-foundation.yml` não foi executado no GitHub.

## Execução ENG-007

Fundação do gateway concluída localmente em 29/11/2026. Spring Cloud 2026.0.0, Spring Cloud Gateway 5.1.0, Spring Boot 4.2.0 e Java Temurin 25.0.4.1. O gateway escuta em `http://127.0.0.1:8080`. A única rota encaminhada é `GET /api/v1/identity/foundation`, e ela exige autenticação. Health, liveness e readiness do gateway responderam 200. A chamada anônima da sonda respondeu 401 em `application/problem+json`. Com o identity-service no ar, a sonda autenticada de teste chegou ao health real e recebeu 200. Com o identity-service parado, a mesma sonda recebeu 503 sem endereço interno. Depois do retorno, o schema continuou em dia e a sonda voltou a 200.

O Flyway do identity-service usa `identity_migrator`. O pool de runtime usa `identity_app`, sem superuser e sem `BYPASSRLS`. A migration `V2__identity_runtime_grants` foi aplicada no volume existente. `CREATE TABLE` pela role de runtime foi recusado. Não há RLS.

`services/identity-service`: `.\mvnw.cmd -B verify`, 3 testes, BUILD SUCCESS. `services/gateway`: `.\mvnw.cmd -B verify`, 13 testes executados e 1 ignorado, BUILD SUCCESS. O teste ao vivo foi executado à parte, com `BRASEA_GATEWAY_LIVE=true`.

Frontend: `pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm tokens:check` e `pnpm build` concluídos. A primeira `pnpm test`, com o Maven ainda carregando a máquina, falhou em 2 testes que ainda viam “Carregando”. Depois do pré-carregamento dos mesmos módulos que o roteador importa, a suíte ficou em 142/142. `pnpm test:e2e` ficou em 69/69. O build manteve a entrada em 368,38 kB (117,45 kB gzip) e o CSS em 75,21 kB (12,82 kB gzip). O contraste dos selos aprovados do painel não foi recolorido.

O aviso 401 do Flyway continua vindo dos repositórios declarados no POM pai do Flyway. Os artefatos saem do Maven Central. Nenhuma credencial foi adicionada. O workflow de backend inclui os dois serviços e não foi executado no GitHub. Push não autorizado.

## Próxima missão

BRASEA-ENG-008 — Keycloak & Authentication Integration. Não iniciada. Tokens derivados e a licença da fotografia continuam pendentes. A fotografia continua bloqueando publicação comercial.
