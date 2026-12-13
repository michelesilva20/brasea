# Desenvolvimento local da BRASEA

Use Node 24, pnpm 9.15.4, Java 25, Docker Engine e Docker Compose. Os serviços usam Maven Wrapper. Para uma worktree nova, instale dependências com o lockfile.

~~~powershell
corepack pnpm --version
corepack pnpm install --frozen-lockfile
corepack pnpm exec playwright install chromium
~~~

Se o Corepack não tiver acesso ao cache do usuário, configure COREPACK_HOME para um diretório gravável e repita a instalação do pnpm fixado. Os comandos internos do monorepo também usam o executável pnpm. Habilite o shim do Corepack em um diretório gravável no PATH ou use uma instalação pnpm 9.15.4 já disponível.

## Infraestrutura e aplicação

Execute em PowerShell a partir da raiz da árvore.

~~~powershell
.\scripts\local-secrets.ps1
.\scripts\infra-up.ps1
.\scripts\provision-keycloak.ps1
.\scripts\provision-operations-auth.ps1
~~~

Use terminais próprios para scripts/run-identity.ps1, scripts/run-operations.ps1 e scripts/run-gateway.ps1. Em outro terminal, execute corepack pnpm dev. A plataforma usa http://localhost:5173/login e a demonstração está em /preview/workspace. A landing pode ser iniciada com corepack pnpm --filter @brasea/landing dev --port 4180. O Keycloak usa localhost:8180 e o Mailpit localhost:8025. Os serviços Java usam 8080, 8081 e 8082.

Para ensaio isolado, use uma nova worktree vinculada, um .env gerado nessa árvore e um COMPOSE_PROJECT_NAME dedicado (por exemplo, brasea-eng-020). As portas canônicas precisam estar disponíveis para esse ensaio. Preserve os volumes do projeto existente e confirme o nome do projeto e dos volumes antes de usar os scripts. O infra-down.ps1 preserva volumes. Consulte o [guia de infraestrutura](../infra/README.md).

## Verificações

- Frontend: pnpm typecheck, pnpm lint, pnpm tokens:check, pnpm test --maxWorkers=1, pnpm build, pnpm build-storybook e pnpm test:e2e.
- Landing: pnpm --filter @brasea/landing build e pnpm --filter @brasea/landing test:e2e.
- Backend: .\mvnw.cmd -B verify dentro de cada serviço. Os testes de integração de dados usam PostgreSQL descartável via Testcontainers.
- Contratos: pnpm openapi:lint.
- Ambiente no ar: scripts/verify-auth.ps1, scripts/verify-auth-login.ps1 e scripts/kafka-smoke.ps1.
