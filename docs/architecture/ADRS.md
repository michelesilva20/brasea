# Registro de decisões

## DEC-052 — Strategic Hybrid Microservices
Status: direção aprovada; detalhes sujeitos a validação.

Cinco serviços de negócio independentes e um Gateway/BFF. Operations mantém pedidos, catálogo, receitas e estoque no mesmo limite transacional. Production controla comandas; Analytics mantém projeções; Bloom oferece inteligência governada; Identity controla organizações e vínculos. O MVP contempla autenticação, catálogo, estoque, receitas, pedidos, cozinha, indicadores, previsões e propostas de reposição. Pagamentos reais, fiscal e autonomia de execução de IA ficam fora do escopo inicial.

## DEC-053 — Modern Enterprise Stack
Status: direção aprovada; detalhes sujeitos a validação.

Java 25 LTS, Spring Boot 4.1.x como família candidata, Spring Cloud, Spring AI 2.0.x, Maven, Spring Security, Spring Modulith, JPA/Hibernate, PostgreSQL, Flyway, Kafka KRaft, React, TypeScript e Vite. Validar BOMs, versões estáveis e compatibilidade por build antes de fixar patches. Testes: JUnit, Mockito, ArchUnit, Testcontainers, WireMock, Playwright. Docker permanece no desenvolvimento e CI, não como requisito da VPS.

## DEC-054 — Domain-Driven Hexagonal Architecture
Status: direção aprovada; detalhes sujeitos a validação.

Organizar por contexto de negócio, com domain, application, ports e adapters. Entidades de domínio não dependem de HTTP, Kafka ou IA. Operations: Order, Product, Recipe, Ingredient, StockBalance e StockReservation. Production: ProductionTicket. Identity: Organization e Membership. Bloom: Conversation e Recommendation. Contratos públicos entre módulos, sem ciclos. Pedido confirmado preserva preço e versão de receita. Reservar todos os ingredientes atomicamente; consumir ao autorizar início do preparo; cancelar antes do preparo libera a reserva; após consumo não há devolução automática.

## DEC-055 — Hybrid Tenant Isolation
Status: direção aprovada; detalhes sujeitos a validação.

Cinco bancos lógicos de negócio e um do Keycloak, inicialmente na mesma instância PostgreSQL. Credenciais independentes; sem consultas cruzadas. Tenant = organização; unidade operacional restringe o acesso. RLS com USING e WITH CHECK, contexto transacional validado, credenciais sem BYPASSRLS. Chaves e referências locais devem impedir cruzamento de tenants. UUID, BigDecimal/NUMERIC, moeda ISO, TIMESTAMPTZ e histórico de movimentos compensatórios. Reserva condicional atômica, ordem estável de bloqueios e rollback integral. Versionamento otimista para cadastros. Projeções não autorizam transações.

## DEC-056 — Governed Contract-First Architecture
Status: direção aprovada; detalhes sujeitos a validação.

REST JSON /api/v1/{service}; OpenAPI 3.1 como referência. Problem Details RFC 9457, idempotência por tenant, ator, operação e hash do corpo; mesma chave e corpo distinto gera conflito. Ações explícitas confirm/cancel/deliver. SSE para cozinha e Bloom; reconexão exige sincronização e deduplicação. Contratos de autenticação revisados para BFF/OIDC; nenhum endpoint próprio recebe senha do Keycloak. Validação de contratos e mudanças incompatíveis no CI.

## DEC-057 — Resilient Hybrid Event Architecture
Status: direção aprovada; detalhes sujeitos a validação.

Kafka com entrega at-least-once e efeitos idempotentes. Outbox na transação de negócio; polling publisher confirma publicação e recupera pendências. Inbox e efeito na mesma transação do consumidor; offset após commit. Eventos versionados, correlationId, causationId, tenant, agregado e versão. Ordenação por chave dentro da partição; não presumir ordem entre tópicos. Retry com backoff e jitter, DLT e replay autorizado. Coreografia como padrão; coordenação seletiva para início da produção: START_PENDING, autorização e consumo em Operations, confirmação em Production. Operations arbitra cancelamento concorrente. Recusa precisa de resposta explícita e estado recuperável.

## DEC-058 — Governed Defense-in-Depth
Status: direção aprovada; detalhes sujeitos a validação.

Keycloak/OIDC Authorization Code com PKCE; BFF mantém tokens no servidor, cookie HttpOnly/Secure/SameSite e CSRF. Resource servers validam emissor, audiência e validade. Identity mantém vínculo e permissões contextuais; revogação e ações críticas revalidadas. Contas técnicas de privilégio mínimo e delegação do ator quando aplicável. Kafka TLS/autenticação/ACLs. RLS complementar. Bloom L0–L3, ferramentas autorizadas, RAG isolado, evidências e aprovação humana vinculada à proposta. Sem SQL livre, sem segredos em logs. MFA para contas privilegiadas em produção.

## DEC-059 — Modular Experience Architecture
Status: direção aprovada; detalhes sujeitos a validação.

Monorepo, pnpm workspaces para pacotes JS, projetos Maven independentes. React/TypeScript, TanStack Query para estado remoto, Zustand para estado local, React Hook Form/Zod, React Router, Radix, Tailwind e Motion. Workspace, Management, POS, Kitchen e Bloom com Design System Signature Hybrid. Cache segmentado por sessão/tenant/unidade e limpo na troca de contexto. Sem confirmação offline. SSE com recuperação de estado. Bloom utiliza componentes declarativos validados, sem HTML executável. Storybook e testes de acessibilidade e regressão visual.

## DEC-060 — Traditional VPS
Status: direção aprovada; detalhes sujeitos a validação.

Linux, Nginx/TLS, JARs independentes e systemd. PostgreSQL, Kafka e Keycloak instalados diretamente. Frontend estático. Expor somente rotas públicas necessárias; bind local/privado e firewall, usuários de serviço distintos, secrets fora do Git, limites de recursos e logs protegidos. GitHub Actions compila, testa e publica artefatos imutáveis; aprovação antes de produção. Deploy seletivo, health checks e rollback de JARs; migrações compatíveis com versões adjacentes. Backups externos e restauração ensaiada. VPS única é ponto único de falha. Capacidade de 16 GB/4–8 vCPU é hipótese, não contratação. Metas preliminares: p95 confirmação 500 ms, sincronização 3 s, RPO 24 h, RTO 4 h; validar antes de uso comercial.