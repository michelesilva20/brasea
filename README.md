# BRASEA

Food Service Operating System AI-native da EMILABS. Posicionamento: The Modern Table.

Este repositório contém a fundação documental, a experiência de autenticação, a pré-visualização navegável da plataforma, a fundação local de backend e o perfil de negócio da pessoa autenticada. Desde então vieram organização, unidade, RBAC contextual, o operations-service e, na ENG-014, o catálogo de produtos e categorias com RLS real e o Management autenticado. Não há deploy. Estado detalhado em `CURRENT_STATE.md`.

## Estado atual

- Workspace oficial: `C:\projetos\brasea`.
- Remote privado: [github.com/michelesilva20/brasea](https://github.com/michelesilva20/brasea).
- Branch principal: `main`. Fundação em `chore/engineering-foundation`; frontend de autenticação em `feat/authentication-experience` (sem push nem merge nesta etapa).
- Código de negócio: não iniciado. O exemplo Java do Starter permanece apenas no ZIP original.
- Frontend implementado: `/login`, `/forgot-password` e a pré-visualização em `/preview/workspace` (ver `CURRENT_STATE.md`). O formulário valida campos, mas **não autentica**, não envia credenciais, não cria sessão e não envia e-mail. Os outros caminhos `/preview` apenas informam que o módulo não existe.

## Executar o frontend

Requisitos: Node 24 e pnpm 9.15.4 (`corepack` ou instalação existente).

```powershell
pnpm install          # instala as dependências do workspace
pnpm dev              # http://localhost:5173/login
pnpm build            # build de produção de apps/web
pnpm preview          # serve o build em http://localhost:4173
pnpm typecheck        # tsc --noEmit
pnpm lint             # ESLint (inclui jsx-a11y)
pnpm test             # Vitest + Testing Library
pnpm test:e2e         # Playwright (build + preview automáticos); requer `pnpm exec playwright install chromium`
pnpm storybook        # http://localhost:6006
pnpm build-storybook  # saída em packages/ui/storybook-static
pnpm tokens:check     # verifica se os tokens gerados estão atualizados
```

Capturas de Creative QA: `docs/engineering/evidence/BRASEA-ENG-002/` (geradas por `apps/web/e2e/creative-qa.spec.ts`).

## Fundação backend local

Requisitos: Java 25, Docker Engine e Docker Compose. O Maven global não é necessário. Detalhes, portas e versões: `infra/README.md`.

```powershell
powershell -NoProfile -File .\scripts\local-secrets.ps1
powershell -NoProfile -File .\scripts\infra-up.ps1
powershell -NoProfile -File .\scripts\kafka-smoke.ps1
powershell -NoProfile -File .\scripts\run-identity.ps1
powershell -NoProfile -File .\scripts\run-gateway.ps1
powershell -NoProfile -File .\scripts\verify-backend.ps1
powershell -NoProfile -File .\scripts\infra-down.ps1
```

`infra-down` preserva os volumes. O health do identity-service fica em `http://127.0.0.1:8081/actuator/health`. O do gateway fica em `http://127.0.0.1:8080/actuator/health`. O acesso real começa em `http://localhost:5173/login` e a senha é informada somente ao Keycloak.

Leia, nesta ordem: [AGENTS.md](AGENTS.md), [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [CURRENT_STATE.md](CURRENT_STATE.md), [ROADMAP.md](ROADMAP.md).

## Arquitetura prevista

Cinco serviços (identity, operations, production, analytics, bloom) e um gateway-bff. Banco por serviço, contratos primeiro, eventos via Kafka com Outbox/Inbox. Autenticação Keycloak/OIDC com BFF. Produção em VPS Linux tradicional. Neste checkout, o `identity-service` valida access tokens da audiência `brasea-identity` e persiste o perfil de negócio da pessoa autenticada. O gateway mantém a sessão e encaminha o token autorizado, inclusive para `/api/v1/identity/profiles/me`. Não há organização nem unidade. PostgreSQL, Kafka e Keycloak locais estão no Compose de desenvolvimento.

## Stack prevista

Backend da fundação: Java 25, Spring Boot 4.2.0, Spring Cloud 2026.0.0 no gateway e Maven Wrapper 3.10.2 no `identity-service` e no `gateway`. PostgreSQL 18.7, Kafka 4.4.0 e Keycloak 26.8.2 rodam no Compose local. Maven global não foi instalado. Frontend em uso (ENG-002): React, TypeScript, Vite, pnpm workspaces, Tailwind CSS, React Router, React Hook Form + Zod, Motion, Vitest, Testing Library, Playwright e Storybook (versões em `CURRENT_STATE.md`).

## Organização

| Caminho | Função hoje |
| --- | --- |
| `apps/web` | Acesso, área autenticada e Minha conta |
| `packages/` | `ui`, `design-tokens` e `brand-assets` (ENG-002); `api-client` ainda não criado |
| `assets/` | Logos, monogramas, grafismos Bloom e tokens originais dos kits |
| `docs/` | ZIPs originais, bíblias, inventário e relatórios |
| `services/identity-service` | Validação do access token e perfil de negócio |
| `services/gateway` | Entrada HTTP reativa, sessão do BFF e TokenRelay |
| `contracts/` | OpenAPI 3.1 do gateway, do perfil e Problem Details |
| `infra/` | Compose local de PostgreSQL, Kafka e Keycloak. Produção continua em VPS |
| `.cursor/rules/` | Regras persistentes do Cursor (00–11) |
| `scripts/verify-foundation.ps1` | Verificação da fundação (arquivos, docs e ferramentas) |

## Identidade visual

Paleta institucional: Brasa `#A92E23`, Terracota `#E46C42`, Creme `#F6E9D3`, Carvão `#242321`. Tipografia da interface: Poppins (instrução da proprietária, 29/11/2026). O kit oficial ainda registra Plus Jakarta Sans e não foi alterado. Logos originais apenas; não redesenhar.

Carvão `#242321` é cor de marca e superfície escura. `#191817` é o canvas escuro semântico da aplicação. Os JSON dos kits não devem ser sobrescritos.

## Documentação

Índice: [docs/README.md](docs/README.md). Inventário da importação: [docs/governance/package-import.json](docs/governance/package-import.json).

Ainda não recuperados: Product Bible, PRD, registro integral das 63 decisões e detalhamento da fase AI. Não preencher essas lacunas por inferência.

## Contribuição

Branches `feat/`, `fix/`, `docs/`, `chore/`, `refactor/`, `test/`. Conventional Commits. Sem force push e sem commit direto em `main`. Push, merge e deploy só com autorização explícita. Segredos ficam fora do Git.
