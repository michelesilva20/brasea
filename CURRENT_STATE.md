# Estado atual — BRASEA

Em 13/12/2026, a BRASEA-ENG-020 reuniu a linha WEB-002 e o histórico operacional até ENG-019 na branch candidata. O levantamento anterior permanece arquivado em [Panorama do projeto](docs/engineering/panorama-do-projeto.md).

A BRASEA-WEB-002 refinou localmente a entrada `/login` com o conceito Before the Service e alinhou o tema de credenciais e recuperação do Keycloak. A composição preserva a fotografia e o fluxo OIDC do Gateway. [Relatório BRASEA-WEB-002](docs/engineering/reports/BRASEA-WEB-002-RPT.md).

Em 12/12/2026, a BRASEA-WEB-001 implementou localmente a landing institucional The Connected Table em `apps/landing`, com dez cenas, vitrine do Management, tema claro/escuro/sistema e HTML de produção pré-renderizado. POS, Kitchen e Bloom aparecem como visão de produto. Prévia local na porta 4180. Domínio oficial, páginas legais e destino comercial dependem de definição. [Relatório BRASEA-WEB-001](docs/engineering/reports/BRASEA-WEB-001-RPT.md).

Atualizado em 11/12/2026. A ENG-019 está concluída localmente, empilhada na ENG-018 (PR 5) e sem merge: cardápio por unidade no operations-service (módulo `menu`), com seções = categorias do catálogo na ordem da unidade, preço efetivo calculado no servidor (preço da unidade ou do catálogo), pausa manual com motivo, aviso de produto sem ficha técnica e custo por porção, percentual e margem com o preço efetivo (`/menu-item-costs`). Permissões `menu.read` e `menu.availability` (OWNER e MANAGER) e `menu.manage` (OWNER) na matriz `2026.12.11`, migration V7 com RLS ENABLE+FORCE por organização e unidade, contrato `menu.v1.yaml`, rotas no gateway e tela `/app/management/menu`; a página de produtos mostra em quais unidades o produto está. P1–P10 aprovadas pela proprietária em 11/12/2026. Sem pedidos, POS, combos, adicionais, horários ou canais. E2E ao vivo não executado. Relatório: `docs/engineering/reports/BRASEA-ENG-019-RPT.md`.

A ENG-018 continua concluída localmente, em PR empilhado na ENG-017 (PR 4) e sem merge: custo dos ingredientes digitado à mão, com histórico imutável, e custo das fichas técnicas calculado na leitura (módulo `costing` no operations-service), com custo por porção, percentual sobre o preço e margem. Receita com ingrediente sem custo aparece incompleta, sem nenhum valor. Permissões `costs.read` (OWNER e MANAGER) e `costs.manage` (OWNER) na matriz `2026.12.10`, migration V6 com RLS ENABLE+FORCE, contrato `costs.v1.yaml`, rotas no gateway e telas `/app/management/costs` e `/app/management/costs/recipes`. Regras confirmadas pela proprietária em 10/12/2026. Sem fator de correção, mão de obra, energia, embalagem ou impostos. E2E ao vivo não executado. Relatório: `docs/engineering/reports/BRASEA-ENG-018-RPT.md`.

A ENG-017 continua concluída localmente: fichas técnicas da organização no operations-service (módulo `recipes`), com rascunho editável e versões publicadas imutáveis e numeradas, rendimento em porções ou unidade de medida, itens em decimal exato, vínculo opcional com produto (uma ficha ativa por produto), permissões `recipes.read` (OWNER, MANAGER, KITCHEN) e `recipes.manage` (OWNER) na matriz `2026.12.09`, migration V5 com RLS ENABLE+FORCE, contrato `recipes.v1.yaml`, rotas no gateway, componente Recipe Editor em `packages/ui` e telas `/app/management/recipes`, `/new` e `/:id`. Sem custo, sub-receita, fator de perda, reserva ou consumo. P1–P9 aprovadas pela proprietária em 09/12/2026. E2E não executado por decisão dela. Relatório: `docs/engineering/reports/BRASEA-ENG-017-RPT.md`.

A ENG-016 continua concluída localmente: estoque por unidade no operations-service (módulo `inventory`), com saldo por organização + unidade + ingrediente, livro de movimentações imutável (entrada, ajustes, perda, contagem e estorno), quantidades decimais exatas sem arredondamento, nova permissão `inventory.count` (OWNER e MANAGER) na matriz técnica `2026.12.08`, migration V4 com RLS FORCE por organização e unidade, idempotência, contrato `inventory.v1.yaml`, rotas no gateway e Management autenticado em `/app/management/inventory` e `/app/management/inventory/movements`. Sem custo, lotes, validade, estoque mínimo, transferências ou reserva ativa. O E2E ao vivo não foi executado por decisão da proprietária (09/12/2026), que fará os testes. Relatório: `docs/engineering/reports/BRASEA-ENG-016-RPT.md`.

A ENG-015 continua concluída localmente: cadastro de ingredientes e categorias de ingrediente no operations-service (módulo `ingredients`), com fundação de medição exata (massa, volume e contagem em `BigDecimal`, dimensão imutável), permissões `ingredients.read`/`ingredients.manage` na matriz técnica `2026.12.03`, migration V3 com RLS FORCE, idempotência, If-Match/ETag, auditoria, contrato `ingredients.v1.yaml`, rotas no gateway e Management autenticado em `/app/management/ingredients` e `/app/management/ingredient-categories`. Sem estoque, receitas, custos ou fornecedores. Relatório: `docs/engineering/reports/BRASEA-ENG-015-RPT.md`.

A ENG-014 continua concluída localmente: catálogo de produtos e categorias no operations-service, com RLS real, autorização via Identity, idempotência, optimistic locking, auditoria, contrato `catalog.v1.yaml`, rotas no gateway e Management autenticado (Produtos e Categorias). Relatório: `docs/engineering/reports/BRASEA-ENG-014-RPT.md`. A ENG-013 permanece concluída (`docs/engineering/reports/BRASEA-ENG-013-RPT.md`).

## Local e Git

- Workspace oficial: `C:\projetos\brasea`.
- Os caminhos `C:\projetos\dev\brasea` e `C:\projetos\dev\brasea-engineering-os` não são o workspace vigente.
- Remote privado: https://github.com/michelesilva20/brasea (`visibility=PRIVATE`, confirmado em ENG-001-FIX). Sem push/merge.
- Branch da ENG-019: `claude/project-thread-vzips4`, a partir de `ef4cd7a` (`origin/claude/project-thread-op6jiz`, com a ENG-018). Sem merge ou deploy.
- Branch da ENG-018: `claude/project-thread-nn3uv4`, a partir de `f1abfd7` (tip da ENG-017). Sem merge ou deploy.
- Branch da ENG-017: `claude/project-thread-e9m3kp`, a partir de `93fdb18` (`main` `0771d0a` + missão). Sem merge ou deploy.
- Branch da ENG-016: `feat/eng-016-inventory-management`, criada a partir de `7509b03`. Sem push, merge ou deploy.
- Branch da ENG-015: `feat/eng-015-ingredient-management`, criada a partir de `647170d`; PR 2 aberto, aprovado pela proprietária em 08/12/2026, merge ainda não feito.
- Branch da ENG-014: `feat/eng-014-products-categories`, criada a partir de `4058321` (tip da ENG-013). Merge em `main` e push autorizados pela proprietária em 01/12/2026, condicionados ao quality gate.

## Código e testes

- Frontend: `apps/web` (`/login`, `/forgot-password`, `/app`, `/app/workspace`, `/preview/*`, 404) e `packages/{ui,design-tokens,brand-assets}`.
- Autenticação local: realm Keycloak `brasea`, cliente confidencial `brasea-gateway`, Authorization Code com PKCE S256, sessão em memória no gateway e cookie `BRASEA_SESSION` HttpOnly. A senha é informada somente ao Keycloak. O identity-service persiste o perfil, a organização, a unidade e o vínculo. Desde a ENG-011, o vínculo pode ser OWNER, MANAGER, CASHIER ou KITCHEN, com permissões da matriz técnica `2026.11.30` e escopo de unidade para os papéis subordinados. Não há RBAC além dessa matriz, convite, cobrança, landing, módulos de negócio nem deploy.
- Layout da plataforma (29/11/2026, instrução explícita da proprietária): casca e Visão geral aprovadas. A ENG-005 tornou essa casca navegável em `/preview`, sem transformar os módulos em produto. A Visão geral continua em `/preview/workspace`, com os mesmos dados de exemplo e sem vínculo com a sessão. Os demais destinos (`/preview/management`, produtos, estoque, pedidos, vendas, operação, equipe, financeiro, relatórios, configurações e `/preview/bloom`) abrem uma página que declara o módulo indisponível. `/app` e `/app/workspace` exigem sessão. Com organização persistida, o workspace mostra o nome real e o vínculo de proprietário. Sem organização, a entrada autenticada leva ao onboarding. `/app/account` mostra o perfil persistido. `/app/settings/organization` e `/app/settings/units` editam o contexto autorizado.
- Preferência visual da sidebar em `localStorage['brasea.sidebar']` (`expanded` ou `collapsed`). Não guarda pessoa, sessão ou permissão. Avisos marcados como lidos existem só na memória da tela.
- Execução em 29/11/2026, ao fim de ENG-004: `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros; `pnpm test` 129/129; `pnpm test:e2e` 64/64 (Chromium); `pnpm build` e `pnpm build-storybook` concluídos. Uma primeira passagem do e2e teve 2 falhas (logo ainda não decodificado e foto que mudava de lugar entre login e recuperação); a altura do cartão de acesso foi fixada e a leitura do logo passou a esperar o carregamento. A repetição completa ficou em 64/64.
- Design System (`packages/ui`): cartões, modal centralizado, confirmação, stepper, wizard, formulários adicionais, feedback, navegação, padrões de página, componentes de assinatura e primitives de movimento. A Visão geral passou a usar `MetricCard` e `SegmentedControl` com as mesmas classes visuais. Tipografia permanece Poppins. Sem Radix: o foco do modal foi implementado no próprio pacote.
- Cobertura percentual: não medida.

- Área autenticada na casca aprovada (11/12/2026, pedido da proprietária: "eu quero o front que eu aprovei"): `/app/*` deixou o cabeçalho provisório e usa a mesma casca de `/preview` (`ShellLayout`): sidebar fixa com logo, cartão de organização e unidade (seletores reais do Identity), navegação e cartão Bloom; barra superior com busca (Ctrl K), avisos, tema e menu do perfil. Os itens vêm das permissões efetivas do vínculo: Visão geral; Catálogo, Ingredientes e Estoque com `management.access` e a permissão de cada seção; Empresa (`organization.update`), Unidades (`unit.create`), Equipe (`membership.read`) e Minha conta. O menu do perfil traz o nome, e-mail e papel reais, as experiências autorizadas e Sair. Os avisos dizem que ainda não há serviço de avisos, sem exemplos. O hero da Visão geral autenticada usa a fotografia e as pétalas do desenho aprovado. Nada de `/preview` (Helena, Forno 27, números) entra em `/app`. Evidências em `docs/engineering/evidence/APP-SHELL/`. Execução local (cloud, Node 22): `pnpm typecheck`, `pnpm lint`, `pnpm format:check`, `pnpm tokens:check` sem erros; `pnpm test` 227/227; `pnpm build` concluído; Playwright `auth.spec` + `shell.spec` 48/48; axe-core sem violações A/AA em `/app/workspace` e `/app/settings/team` (claro e escuro, API simulada). Specs `*-live` ajustadas (Sair no menu do perfil, busca pelo botão "Abrir busca"), não executadas.

## Frontend

- Stack (versões instaladas): React 19.3.1, Vite 8.4.0, Tailwind CSS 4.3.5, React Router 8.5.3, React Hook Form 7.92.0, Zod 4.6.7, Motion 14.14.0, Lucide 1.83.0, Fontsource Poppins variável (OFL-1.1; instrução da proprietária em 29/11/2026), Vitest 5.1.2, Playwright 1.65.1, Storybook 10.6.9, ESLint 10.16.0, TypeScript 6.0.3. Node 24.16.0, pnpm 9.15.4.
- Tema claro/escuro/sistema; preferência em `localStorage['brasea.theme']`. A sidebar usa `brasea.sidebar`. A organização e a unidade escolhidas na interface usam `brasea.organization` e `brasea.unit`, revalidadas pelo servidor.
- `/login` inicia o fluxo OIDC no gateway. O formulário de credenciais da interface permanece apenas como fixture de teste e não é montado. A recuperação abre o fluxo oficial do Keycloak. Uma mensagem local foi capturada pelo Mailpit e apagada; a senha de desenvolvimento não foi alterada.
- Tokens: JSON oficiais → `packages/design-tokens` (gerador). **Tokens DERIVADOS pendentes de homologação** (borda de controle, foco, hover/active, desabilitado, alturas de botão/campo, largura do formulário). Ver `docs/engineering/design-system-foundation.md`.
- Bundle de produção após a ENG-005 (`pnpm build`, Vite 8.4.0): entrada `index` 368,38 kB (117,45 kB gzip). CSS 75,21 kB (12,82 kB gzip). Antes desta missão, no mesmo commit-base, o JS único era 599,78 kB (193,52 kB gzip) e o Vite avisava chunk acima de 500 kB. O aviso não aparece mais. O limite de aviso não foi elevado. Gráficos e páginas de acesso carregam em chunks separados.
- Acesso alinhado à plataforma (29/11/2026, pedido da proprietária depois de aprovar o front): `/login`, `/forgot-password` e 404 usam o mesmo canvas e o mesmo cartão da Visão geral — marca e formulário à esquerda, fotografia com fade e pétalas à direita (no celular, a foto fica na base do cartão). A coluna do formulário continua em no máximo 480 px. As credenciais passaram a ser preenchidas no tema Keycloak, que reutiliza a paleta, a Poppins e o logotipo.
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
- Maven global: ausente. Maven Wrapper 3.10.2 em `services/identity-service`, `services/gateway` e `services/operations-service`.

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

## Execução ENG-008

Integração local de autenticação concluída em 29/11/2026, com a recuperação de acesso bloqueada. Origem canônica do Keycloak: `http://localhost:8180`. O navegador fala com `http://localhost:5173`, e o Vite encaminha `/api`, `/oauth2` e `/login/oauth2` ao gateway em `127.0.0.1:8080`. O issuer publicado é `http://localhost:8180/realms/brasea`. Redirect fixo: `http://localhost:5173/login/oauth2/code/keycloak`. Pós-logout: `http://localhost:5173/login`.

O realm `brasea` está versionado em `infra/keycloak/realm/brasea-realm.json`, sem segredo. `scripts/provision-keycloak.ps1` cria ou reconcilia o realm, o cliente e o usuário sintético `brasea.dev`. A senha e o client secret ficam só em `infra/compose/.env`, ignorado pelo Git. Cadastro público, Direct Access Grants, fluxo implícito, device flow e service account estão desligados. PKCE S256 é exigido no cliente e incluído pelo gateway. A audiência do access token é `brasea-identity`.

A sessão do BFF é WebSession em memória, com rotação do identificador após o login. Cookie `BRASEA_SESSION`: HttpOnly, SameSite=Lax, Path=/, Secure desligado apenas no HTTP local. CSRF permanece ativo. O cookie `XSRF-TOKEN` é legível pelo JavaScript e o logout é `POST /api/v1/auth/logout` com o cabeçalho `X-XSRF-TOKEN`. `GET /api/v1/auth/session` devolve somente `authenticated`, e, quando há sessão, `subject` e `displayName`. Não devolve token.

`GET /api/v1/identity/foundation` continua sendo a sonda de health. A prova do JWT é `GET /api/v1/identity/whoami`, no identity-service, alcançada pelo gateway com TokenRelay. A consulta ao vivo devolveu a audiência `brasea-identity` e não continha token. O logout do BFF respondeu 302 para `http://localhost:8180/realms/brasea/protocol/openid-connect/logout`, e o Keycloak devolveu o navegador a `http://localhost:5173/login`. A sessão seguinte estava anônima. Isso não revoga access tokens JWT já emitidos.

Mailpit 1.27.1 escuta em `127.0.0.1:8025` e `127.0.0.1:1025`. O realm aponta o SMTP para ele. O fluxo oficial de redefinição produziu uma mensagem local, depois apagada, sem troca da senha. A fotografia gastronômica não foi copiada para o tema. O contraste dos selos do painel permanece dívida técnica.

`services/gateway`: `.\mvnw.cmd -B verify`, 17 testes, 1 ignorado, BUILD SUCCESS. `services/identity-service`: `.\mvnw.cmd -B verify`, 4 testes, BUILD SUCCESS. Frontend: `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros. `pnpm test` 143/143. `pnpm test:e2e` 66/66 no Chromium. `pnpm build` concluiu com a entrada em 367,41 kB (117,18 kB gzip) e o CSS em 75,54 kB (12,85 kB gzip). `pnpm build-storybook` concluiu. `scripts/verify-foundation.ps1`: REQUIRED PASS. `scripts/verify-auth.ps1` e `scripts/verify-auth-login.ps1` concluíram sem imprimir segredo. O tema do Keycloak ficou sem rolagem horizontal de 1920×1080 até 320 px de largura. A fonte computada foi Poppins. O canvas escuro medido foi `rgb(25, 24, 23)`. A recuperação oficial gerou uma mensagem em Mailpit, com assunto de redefinição, para o usuário sintético; a mensagem foi apagada em seguida e a senha não foi trocada. O workflow de backend não foi executado no GitHub. Push não autorizado.

## Execução ENG-009

Perfil de negócio concluído localmente em 30/11/2026. O Keycloak continua dono da autenticação. O identity-service passou a ser dono do perfil. A identidade externa é issuer + subject do access token validado. E-mail não identifica a pessoa e não vincula contas. Não há senha, token, organização nem permissão na tabela.

`PUT /api/v1/identity/profiles/me` cria ou devolve o próprio perfil. `GET` só consulta. `PATCH` altera somente o nome de apresentação e exige `If-Match`. Ausência do cabeçalho responde 428. Versão antiga responde 412. O provisionamento inicial fica desligado no arquivo base e ligado apenas nos perfis `local` e `test`. A migration `V3__create_user_profiles` foi aplicada no volume existente, sobre V1 e V2. `identity_app` não recebe DDL nem UPDATE/DELETE da auditoria.

No PostgreSQL local ficou um perfil, id `1eec6b79-8c7e-4b85-830c-1e3c762b10ed`, status `ACTIVE`, versão 4 depois das capturas. A auditoria tem um `PROFILE_PROVISIONED` e quatro `PROFILE_UPDATED`. O fluxo `scripts/verify-profile.ps1` autenticou, provisionou com 201, atualizou o nome para “Usuário da plataforma”, fez logout e, no novo login, leu o mesmo id e o nome atualizado. A resposta não trouxe token nem organização.

`/app/account` é Minha conta. A barra autenticada usa o nome persistido. A pré-visualização continua com Helena Lima e Forno 27, separada da sessão. Não há story nova: nenhum componente novo entrou em `packages/ui`.

`services/identity-service`: `.\mvnw.cmd -B verify`, 15 testes, BUILD SUCCESS. `services/gateway`: a primeira `.\mvnw.cmd -B verify`, sob carga, teve 1 timeout 504 na sonda já existente. A repetição completa, depois, ficou em 17 testes, 0 falhas, 1 ignorado, BUILD SUCCESS. Frontend: `pnpm typecheck`, `pnpm lint`, `pnpm format:check` e `pnpm tokens:check` sem erros. `pnpm test` 146/146 na repetição sem carga paralela. `pnpm test:e2e` teve 8 timeouts na primeira passagem, com 58 aprovados; a repetição só desses 8 passou. `pnpm build` deixou a entrada em 368,53 kB (117,46 kB gzip) e o CSS em 75,77 kB (12,89 kB gzip). Minha conta sai em chunk próprio. `pnpm build-storybook` concluiu. Redocly CLI 2.14.0 aceitou os dois contratos, com 12 avisos e nenhum erro. `scripts/verify-foundation.ps1`: REQUIRED PASS. O workflow de backend não foi executado no GitHub. Push não autorizado.

## Execução ENG-010

Concluída localmente em 30/11/2026 na branch `feat/eng-010-organizations-business-units`. O identity-service ganhou organização, unidade, membership OWNER, onboarding atômico, idempotência durável e RLS forçado. A V4 foi aplicada no volume local, sobre V1–V3, e a segunda subida não migrou de novo. O perfil `1eec6b79-8c7e-4b85-830c-1e3c762b10ed` foi preservado. O bootstrap não cria OWNER em organização alheia.

A criação de organização fica desligada no arquivo base e ligada nos perfis `local` e `test`. O proprietário sai do perfil autenticado. O cliente não envia papel nem dono. Uma atualização de perfil sem mudança de nome normalizado não grava auditoria nem avança a versão.

O gateway encaminha somente os caminhos de organização e unidade, com TokenRelay, e o CORS aceita `Idempotency-Key`. O frontend autenticado tem `/app/onboarding`, seletores e as rotas `/app/settings/organization` e `/app/settings/units`. A pré-visualização não foi ligada à sessão.

`services/identity-service`: `.\mvnw.cmd -B verify`, 23 testes, 0 falhas, BUILD SUCCESS. `IdentityArchitectureTest`: 4 testes, 0 falhas, Java 25.0.4.1, BUILD SUCCESS. `services/gateway`: `.\mvnw.cmd -B verify`, 17 testes, 0 falhas, 1 ignorado (`GatewayIdentityLiveIT`), BUILD SUCCESS. O navegador criou a organização de `brasea.dev` e a de `brasea.isolada`. O cruzamento respondeu 404 e o banco manteve os criadores separados. Redocly CLI 2.14.0 aceitou os contratos, com 12 avisos e nenhum erro; a CI remota não rodou. Em 30/11/2026, na sequência: `pnpm typecheck` 27,9 s, `pnpm lint` 37,9 s, `pnpm format:check` 14,9 s, `pnpm tokens:check` 3,7 s, `pnpm openapi:lint` 16,6 s, Vitest 148/148 em 123,5 s, Playwright 66/66 em 251,2 s na porta 4174, `pnpm build` em 8,2 s e `pnpm build-storybook` em 39,6 s. Todos com exit code 0. A entrada de produção ficou em 371,83 kB (118,47 kB gzip) e o CSS em 76,24 kB (12,96 kB gzip). Capturas em `docs/engineering/evidence/BRASEA-ENG-010/`.

## Execução ENG-011

Concluída localmente em 30/11/2026 na branch `feat/eng-011-rbac-tenant-context`. A base é `f474561`. O catálogo técnico `2026.11.30` autoriza só as permissões listadas no README do identity-service. A V5 isola memberships, atribuições e a leitura de unidades. A V6, aplicada no volume local sem editar a V5, retira o UPDATE de `external_issuer` e `external_subject` da role `identity_app`. Quatro vínculos OWNER existentes foram preservados. Três vínculos subordinados foram criados pela API na Casa Aurora Editada: gestor e caixa na Unidade Aurora Centro, cozinha na Unidade Aurora Norte.

A verificação nova do identity-service, depois da V6, foi `.\mvnw.cmd -B verify`: 31 testes, 0 falhas, incluindo ArchUnit 4/4, BUILD SUCCESS. O ensaio de navegador `roles-live.spec.ts` passou em 2,4 min com os quatro papéis, a revogação na sessão ainda aberta e axe sem violação nova na Equipe, nos temas claro e escuro. `pnpm build` concluiu em 6,95 s: entrada `index-GC8SFWyO.js` 372,87 kB (118,71 kB gzip) e CSS `index-BZsIfa7d.css` 76,44 kB (12,99 kB gzip). `scripts/verify-foundation.ps1`: REQUIRED PASS. Sem push, merge ou deploy.

## Execução ENG-012

Concluída localmente em 30/11/2026 na branch `feat/eng-012-intelligent-workspace`. A base é `e8ca69d`. O código verificado no quality gate é `21fcebd`. `/app/workspace` passou a ser a central autenticada. O catálogo em `apps/web/src/experiences/workspace/catalog.ts` separa autorização e disponibilidade. Management, POS, Kitchen e Bloom aparecem apenas quando a permissão efetiva existe e permanecem “Ainda não disponível”. Minha conta, organização, unidades e equipe continuam nos destinos reais. A pré-visualização não foi redesenhada nem ligada à sessão.

O ensaio `workspace-live.spec.ts` passou em 2,0 min com os quatro papéis, axe sem violação no workspace claro e escuro, e sem scroll horizontal nos viewports pedidos. A lista vazia de organizações da captura `sem-organizacao.png` foi interceptada no navegador; não havia identidade sintética sem empresa. `pnpm build` no gate: `index-CWMPaG77.js` 374,41 kB (119,14 kB gzip) e CSS `index-6DNvk2cm.css` 76,95 kB (13,10 kB gzip). Sem push, merge ou deploy.

## Execução ENG-013

Concluída localmente em 30/11/2026 na branch `feat/eng-013-operations-foundation`. A base é `4f460a2`. O operations-service sobe em `127.0.0.1:8082`, usa o banco `brasea_operations`, schema `operations`, roles `operations_migrator`/`operations_app`, Resource Server com audiência `brasea-operations` e Spring Modulith 2.2.0 só para verificação modular. O gateway faz TokenRelay de `GET /api/v1/operations/context`. O Identity expõe `POST /api/v1/identity/internal/authorization` apenas entre serviços. O script `scripts/provision-operations-auth.ps1` acrescenta a audiência no cliente gateway e cria o cliente `brasea-operations` sem resetar senhas.

Quality gate: operations 24/24, identity 34/34, gateway 18/18 (1 ignorado), OpenAPI lint exit 0 com 17 avisos. Smoke dos quatro papéis, fail-closed com Identity parado (`IDENTITY_UNAVAILABLE`) e revogação do MANAGER (200 → 403 → 200) foram executados de verdade. Frontend não foi alterado. Sem push, merge ou deploy.

## Execução ENG-014

Concluída localmente em 02/12/2026. Módulo `catalog` no operations-service (Spring Modulith: `foundation` + `catalog`). V2 cria `product_categories`, `products`, `catalog_audit` e `catalog_idempotency`, com FK composta por organização, unicidade de SKU e nome por organização, RLS FORCE (leitura por organização; escrita exige `catalog.manage`), grants por coluna sem DELETE e gatilhos contra a corrida arquivar × associar. A V2 foi aplicada no volume local. OWNER gerencia; MANAGER lê com unidade atribuída; CASHIER e KITCHEN sem catálogo. Money: BRL, 0,01 a 999.999,99, sem arredondamento. SKU informado, único por organização. O gateway publica só as rotas do catálogo, remove `Brasea-Actor-Token` e aceita no CORS a origem da `public-base-url`. `/app/management/products` e `/app/management/categories` usam o Design System; Management fica disponível só com `catalog.read`. ArchUnit único 1.5.1.

Quality gate: operations 53/53, identity 34/34, gateway 21 (1 ignorado), OpenAPI válido com 18 avisos, Vitest 188/188, Playwright 66/66 (porta 4174), build (entrada 379,64 kB), Storybook, `verify-foundation.ps1` REQUIRED PASS, E2E ao vivo 1/1 com 28 capturas em `docs/engineering/evidence/BRASEA-ENG-014/`. Ambiente desta máquina: Docker Desktop precisou ter pastas de sockets antigos renomeadas; AF_UNIX falha na pasta Temp (`JAVA_TOOL_OPTIONS=-Djdk.net.unixdomain.tmpdir=C:	mprasea-afunix` na sessão); a 5173 estava ocupada por outro projeto e o ensaio usou 5174.

## Execução ENG-016

Concluída localmente em 08/12/2026. Módulo `inventory` (Spring Modulith: `foundation`, `catalog`, `ingredients`, `inventory`). V4 cria `stock_balances`, `stock_movements` (só SELECT e INSERT) e `inventory_idempotency`, com RLS FORCE por organização e unidade. OWNER registra tudo e estorna; MANAGER registra contagem e perda na unidade atribuída; CASHIER e KITCHEN sem estoque. Quality gate sequencial: operations 122/122, identity 36/36, gateway 25 (1 ignorado), Vitest 226/226, build, lint, typecheck, tokens, OpenAPI e `verify-foundation.ps1` com exit 0; formato exit 0 depois de corrigir o novo contrato. E2E ao vivo e evidências visuais: NOT APPLICABLE por decisão da proprietária. O Docker Desktop precisou de novo ter as pastas de sockets antigos renomeadas (`*.stale-eng016`).

## Execução ENG-017

Concluída localmente em 09/12/2026. Módulo `recipes` (Spring Modulith: `foundation`, `catalog`, `ingredients`, `inventory`, `recipes`). Quality gate sequencial: operations 146/146, identity 37/37, gateway 27 (1 ignorado), Vitest 239/239, typecheck, lint, tokens, OpenAPI (21 avisos), build, Storybook e `verify-foundation.ps1` com exit 0; `format:check` exit 1 só por CRLF da cópia de trabalho, `prettier --check --end-of-line auto` exit 0. E2E: NOT EXECUTED por decisão da proprietária. Docker Desktop: pastas de sockets antigos renomeadas para `*.stale-eng017`.

## Execução ENG-018

Concluída localmente em 10/12/2026. Módulo `costing` (Spring Modulith: mais um módulo além dos cinco anteriores). Quality gate: operations 169/169, identity 38/38, gateway 29 (1 ignorado), Vitest 256/256, Playwright sem backend 66/66, typecheck, lint, tokens, OpenAPI (22 avisos), build, Storybook e `verify-foundation.ps1` com exit 0; `format:check` exit 1 só por CRLF, `prettier --check --end-of-line auto` exit 0. E2E ao vivo: NOT EXECUTED.

## Execução ENG-019

Concluída localmente em 11/12/2026. Módulo `menu` (Spring Modulith). Quality gate sequencial: operations 189/189, identity 39/39, gateway 32 (1 ignorado), Vitest 269/269, typecheck, lint, tokens, OpenAPI (23 avisos), build, Storybook e `verify-foundation.ps1` com exit 0; `format:check` exit 1 só por CRLF, `prettier --check --end-of-line auto` exit 0. E2E ao vivo: NOT EXECUTED por decisão da proprietária.

## Próxima missão

BRASEA-ENG-020 — pedidos, sem missão aprovada. Pendentes: merge dos PRs da ENG-017, ENG-018 e ENG-019, nessa ordem, e testes manuais das ENG-016 a ENG-019. Tokens derivados e a licença da fotografia continuam pendentes. A sessão do gateway continua em memória. `GatewayIdentityLiveIT` permanece ignorado sem `BRASEA_GATEWAY_LIVE=true`.
