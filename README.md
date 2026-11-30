# BRASEA

Food Service Operating System AI-native da EMILABS. Posicionamento: The Modern Table.

Este repositório contém a fundação documental, a experiência de autenticação (somente interface) e a pré-visualização navegável da plataforma. Não há backend, serviço, autenticação real, sessão nem deploy.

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

Leia, nesta ordem: [AGENTS.md](AGENTS.md), [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [CURRENT_STATE.md](CURRENT_STATE.md), [ROADMAP.md](ROADMAP.md).

## Arquitetura prevista

Cinco serviços (identity, operations, production, analytics, bloom) e um gateway-bff. Banco por serviço, contratos primeiro, eventos via Kafka com Outbox/Inbox. Autenticação Keycloak/OIDC com BFF. Produção em VPS Linux tradicional. Nenhuma dessas peças está implementada neste checkout.

## Stack prevista

Backend planejado, não instalado: Java 25, Spring, Maven por serviço, PostgreSQL, Kafka, Keycloak. Maven ainda não está no ambiente local. Frontend em uso (ENG-002): React, TypeScript, Vite, pnpm workspaces, Tailwind CSS, React Router, React Hook Form + Zod, Motion, Vitest, Testing Library, Playwright e Storybook (versões em `CURRENT_STATE.md`).

## Organização

| Caminho | Função hoje |
| --- | --- |
| `apps/web` | Experiência de autenticação (login e recuperação) |
| `packages/` | `ui`, `design-tokens` e `brand-assets` (ENG-002); `api-client` ainda não criado |
| `assets/` | Logos, monogramas, grafismos Bloom e tokens originais dos kits |
| `docs/` | ZIPs originais, bíblias, inventário e relatórios |
| `infra/` | Notas de infraestrutura; nenhum provisionamento |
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
