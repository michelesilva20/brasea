# BRASEA

Food Service Operating System da EMILABS. A experiência The Modern Table reúne uma landing institucional, entrada autenticada e gestão de operações gastronômicas.

A branch candidata da ENG-020 consolida as entregas WEB-001 e WEB-002 com catálogo, ingredientes, estoque por unidade, fichas técnicas, custos e cardápio. Pedidos, POS, Kitchen, Analytics e Bloom operacional são frentes futuras. A pré-visualização apresenta dados de exemplo.

| Caminho | Implementação |
| --- | --- |
| apps/web | React, TypeScript e Vite. Acesso, Workspace, conta, organização, unidades, equipe e Management. |
| apps/landing | The Connected Table, com HTML pré-renderizado no build. |
| packages | Design System, Storybook, design tokens e assets oficiais. |
| services/gateway | Gateway/BFF Spring Cloud com sessão, login OIDC/PKCE e rotas permitidas explicitamente. |
| services/identity-service | Perfil, organizações, unidades e autorização contextual. |
| services/operations-service | Catálogo, ingredientes, estoque, fichas, custos e cardápio. Flyway e isolamento RLS no PostgreSQL. |
| contracts/openapi | Contratos públicos e internos e respostas Problem Details. |
| infra | Compose de desenvolvimento com PostgreSQL, Kafka KRaft, Keycloak e Mailpit. |

O backend usa Java 25, Spring Boot e Maven Wrapper. O frontend usa Node 24 e pnpm 9.15.4. A senha é informada no Keycloak e os tokens ficam no servidor. O Kafka tem infraestrutura de desenvolvimento e smoke de publicação e consumo. Spring AI, pgvector e eventos de negócio seguem planejados. A arquitetura de produção prevê VPS Linux com Nginx/TLS e systemd.

## Rodar e testar

~~~powershell
corepack pnpm install --frozen-lockfile
.\scripts\local-secrets.ps1
.\scripts\infra-up.ps1
.\scripts\provision-keycloak.ps1
.\scripts\provision-operations-auth.ps1
~~~

Em terminais separados, execute scripts/run-identity.ps1, scripts/run-operations.ps1, scripts/run-gateway.ps1 e corepack pnpm dev. A plataforma abre em http://localhost:5173/login. A landing pode ser iniciada com pnpm --filter @brasea/landing dev --port 4180. Os segredos locais ficam no .env ignorado pelo Git.

Consulte o [guia de desenvolvimento](docs/development.md) para comandos e testes, o [guia de infraestrutura](infra/README.md) para portas e volumes, o [estado atual](CURRENT_STATE.md) para evidências, o [roadmap](ROADMAP.md) para entregas e o [índice documental](docs/README.md) para arquitetura e fontes oficiais. As regras de contribuição e escopo estão em [AGENTS.md](AGENTS.md).
