# BRASEA

Food Service Operating System AI-native da EMILABS. Posicionamento: The Modern Table.

Este repositório está em fundação documental. Não há aplicação, serviço, cobertura de testes nem deploy ativos.

## Estado atual

- Workspace oficial: `C:\projetos\brasea`.
- Remote privado: [github.com/michelesilva20/brasea](https://github.com/michelesilva20/brasea).
- Branch principal: `main`. Trabalho de fundação em `chore/engineering-foundation` (sem merge nesta etapa).
- Código de negócio: não iniciado. O exemplo Java do Starter permanece apenas no ZIP original.
- Desenvolvimento de interfaces e serviços: não autorizado até nova instrução.

Leia, nesta ordem: [AGENTS.md](AGENTS.md), [PROJECT_CONTEXT.md](PROJECT_CONTEXT.md), [CURRENT_STATE.md](CURRENT_STATE.md), [ROADMAP.md](ROADMAP.md).

## Arquitetura prevista

Cinco serviços (identity, operations, production, analytics, bloom) e um gateway-bff. Banco por serviço, contratos primeiro, eventos via Kafka com Outbox/Inbox. Autenticação Keycloak/OIDC com BFF. Produção em VPS Linux tradicional. Nenhuma dessas peças está implementada neste checkout.

## Stack prevista

Planejada, não instalada como produto: Java 25, Spring, Maven por serviço, PostgreSQL, Kafka, Keycloak, React, TypeScript, Vite, pnpm. Maven ainda não está no ambiente local e não é requisito da fundação.

## Organização

| Caminho | Função hoje |
| --- | --- |
| `apps/` | Reservado às experiências web e landing |
| `packages/` | Reservado a UI, tokens, cliente de API e marca; catálogo em `packages/brand-assets/` |
| `assets/` | Logos, monogramas, grafismos Bloom e tokens originais dos kits |
| `docs/` | ZIPs originais, bíblias, inventário e relatórios |
| `infra/` | Notas de infraestrutura; nenhum provisionamento |
| `.cursor/rules/` | Regras persistentes do Cursor (00–11) |
| `scripts/verify-foundation.ps1` | Verificação da fundação (arquivos, docs e ferramentas) |

## Identidade visual

Paleta institucional: Brasa `#A92E23`, Terracota `#E46C42`, Creme `#F6E9D3`, Carvão `#242321`. Tipografia: Plus Jakarta Sans. Logos originais apenas; não redesenhar.

Carvão `#242321` é cor de marca e superfície escura. `#191817` é o canvas escuro semântico da aplicação. Os JSON dos kits não devem ser sobrescritos.

## Documentação

Índice: [docs/README.md](docs/README.md). Inventário da importação: [docs/governance/package-import.json](docs/governance/package-import.json).

Ainda não recuperados: Product Bible, PRD, registro integral das 63 decisões e detalhamento da fase AI. Não preencher essas lacunas por inferência.

## Contribuição

Branches `feat/`, `fix/`, `docs/`, `chore/`, `refactor/`, `test/`. Conventional Commits. Sem force push e sem commit direto em `main`. Push, merge e deploy só com autorização explícita. Segredos ficam fora do Git.
