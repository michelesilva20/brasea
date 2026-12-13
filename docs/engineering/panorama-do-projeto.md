# BRASEA — O que temos e o que falta

Levantamento de 13/12/2026 no workspace oficial `C:\projetos\brasea`. Base executada e analisada: `feat/brasea-web-002-authentication-experience`, commit `193d6da`. Os demais commits citados foram inspecionados no Git local.

## Estado do produto

A BRASEA é o sistema operacional para food service da EMILABS. A base atual reúne uma landing institucional, a entrada da plataforma, um Workspace autenticado e as primeiras rotinas de Management. O checkout chega à ENG-016 no núcleo operacional. Fichas técnicas, custos e cardápio têm código e relatórios em uma linha de desenvolvimento que divergiu desta base antes das entregas visuais mais recentes. O fluxo de venda e preparo ainda está por construir.

| Área | O que existe no checkout | Limite atual |
| --- | --- | --- |
| Landing institucional | The Connected Table em `apps/landing`, com dez cenas, vitrine do Management, tema claro/escuro/sistema e HTML pré-renderizado no build. | Domínio oficial, páginas legais, destino comercial e publicação pendentes. POS, Kitchen e Bloom aparecem como visão de produto. |
| Entrada e recuperação | Before the Service em `/login` e `/forgot-password`. As telas encaminham ao fluxo oficial. O Keycloak tem tema próprio para credenciais e recuperação. | Login, callback, logout e recuperação completos dependem do ambiente integrado. O Mailpit captura e-mail local. O relatório histórico registra recebimento de e-mail, com troca de senha pendente. |
| Workspace | `/app/workspace` exige sessão. Casca com navegação, busca, preferência de tema e seletores reais de organização/unidade. O catálogo considera permissão e disponibilidade. | Avisos ainda sem serviço próprio. A busca usa os destinos da interface. |
| Demonstração | `/preview/workspace` mostra a Visão geral com dados estáticos. A casca permite navegar pelos destinos de demonstração, incluindo Management e Bloom. | Indicadores e gráficos são exemplos. Os destinos sem módulo exibem indisponibilidade. |
| Conta e organização | `/app/account`, `/app/onboarding` e `/app/settings/{organization,units,team}`. Perfil de negócio persistido, organizações, unidades, vínculos, atribuição de papéis e escopo por unidade. | Convites, transferência de propriedade e cobrança pendentes. |
| Catálogo · ENG-014 | `/app/management/{products,categories}`. Produtos e categorias por organização, SKU único por organização, preço em BRL, arquivamento, trilha de auditoria, idempotência e controle de concorrência. | Uso do catálogo em venda depende do fluxo de pedidos. |
| Ingredientes · ENG-015 | `/app/management/{ingredients,ingredient-categories}`. Categorias próprias e medidas exatas com massa, volume e contagem. Dimensão da medida é imutável. | Fornecedores e compras pendentes. |
| Estoque · ENG-016 | `/app/management/inventory` e `/app/management/inventory/movements`. Saldo por ingrediente e unidade, livro imutável, entradas, ajustes, perdas, contagens e estornos. | Lotes, validade, mínimos, transferências e reserva por pedido pendentes. O teste integrado ao vivo da missão foi reservado à proprietária. |
| Design System | `packages/ui`, `packages/design-tokens` e `packages/brand-assets`. Componentes React, Storybook, tokens gerados a partir dos kits, Poppins, logos originais e preferência de movimento reduzido. | Homologação de tokens derivados, comprovação da origem/licença da fotografia de acesso e validação abrangente de WCAG 2.2 AA pendentes. |

## Como o código se organiza

- **Frontend.** React, TypeScript, Vite e pnpm, com React Router, Tailwind CSS, React Hook Form, Zod e Motion. `apps/web` agrupa as experiências por feature. A landing usa a mesma marca e os tokens em um aplicativo separado. O código de acesso e as rotas reais ficam em [routes.tsx](../../apps/web/src/app/router/routes.tsx).
- **Gateway/BFF.** Spring Cloud Gateway na porta 8080. Aplica lista explícita de rotas, negação por padrão, correlation ID, CSRF e TokenRelay. A sessão fica em memória no Gateway. O cookie `BRASEA_SESSION` é HttpOnly e os tokens ficam no servidor. A autenticação usa Authorization Code com PKCE S256 e cliente confidencial do realm `brasea`.
- **Identity.** Java 25 e Spring, porta 8081. Valida o access token com a audiência `brasea-identity`, mantém perfil e contexto empresarial no próprio banco e decide a autorização consumida pelo Operations. A matriz técnica da base é `2026.12.08`, com OWNER, MANAGER, CASHIER e KITCHEN.
- **Operations.** Java 25 e Spring, porta 8082. Usa audiência `brasea-operations`, consulta Identity para autorização e trabalha com seu próprio banco. Flyway V1–V4 cobre a fundação, catálogo, ingredientes e estoque. As políticas de PostgreSQL RLS aplicam isolamento organizacional e, no estoque, de unidade. As permissões da interface organizam a navegação. As decisões de acesso aos dados cabem aos serviços.
- **Infra e contratos.** O Compose de desenvolvimento inclui PostgreSQL, Kafka em KRaft, Keycloak e Mailpit. A instância PostgreSQL provisiona bancos lógicos independentes. Health checks e scripts PowerShell dão suporte à execução local. Há sete contratos OpenAPI ativos e um esquema comum de erros. O workflow `backend-foundation.yml` inspecionado define validação de contratos e Maven por serviço. Sua execução remota não foi acompanhada.

Fontes: [Gateway](../../services/gateway/README.md), [Identity](../../services/identity-service/README.md), [Operations](../../services/operations-service/README.md), [contratos](../../contracts/openapi/) e [Compose](../../infra/compose/compose.yaml).

## Entregas em outras branches

| Missão | Branch e referência local | Implementação encontrada |
| --- | --- | --- |
| ENG-017 · Fichas técnicas | `claude/project-thread-e9m3kp` / `5f1750c` | Ficha por produto, rascunho com ingredientes e passos, publicação em versões imutáveis, permissões de receitas e migration V5. |
| ENG-018 · Custos | `claude/project-thread-nn3uv4` / `0d9b553` | Histórico de custos de ingredientes, custo da ficha e por porção, telas e painel de custos, permissões próprias e migration V6. |
| ENG-019 · Cardápio | `claude/project-thread-vzips4` / `d33983c` | Cardápio por unidade, ordenação, preço próprio opcional, pausa e retomada, custo e margem pelo preço efetivo, contrato OpenAPI e migration V7. |

A ENG-019 contém as duas missões anteriores. A base executada contém a casca autenticada de `52491ed`, a landing e a revisão de acesso. `git rev-list --left-right --count HEAD...claude/project-thread-vzips4` retornou `6 23` antes da atualização deste documento. Integrar as duas linhas e validar o resultado segue pendente. Os resultados das respectivas branches constam dos relatórios de missão versionados nelas. Nenhum desses incrementos foi executado neste levantamento.

## O que ainda falta

| Frente | Pendência |
| --- | --- |
| Pedidos, POS e Kitchen | Fluxo de venda, pedido com preço e versão da receita preservados, transições de estado e operação de cozinha. Pagamento real e emissão fiscal estão fora do MVP documentado. |
| Operação conectada | Reserva atômica dos ingredientes, consumo ao autorizar preparo, liberação no cancelamento anterior ao consumo e reconciliação. Outbox/Inbox e consumidores idempotentes para eventos de negócio. O broker local é infraestrutura de desenvolvimento. |
| Analytics | Serviço de analytics, ingestão de eventos, dados reais para indicadores e previsões. |
| Bloom | Serviço Bloom, superfícies operacionais, RAG isolado, evidências e autorização de ferramentas. A direção documentada prevê L0–L3 com aprovação humana. DEC-064, provedor e modelo continuam pendentes. |
| Produção e qualidade | Validação integrada das linhas de desenvolvimento, sessão adequada a reinícios e múltiplas instâncias, observabilidade e operação de produção. A arquitetura prevê VPS Linux, Nginx/TLS, JARs e systemd. O Compose é de desenvolvimento. |
| Governança de produto | Product Bible, PRD, documento próprio de escopo do MVP, registro integral das 63 decisões, detalhamento da fase AI, especificações das opções D escolhidas para IA e Bloom e originais DOCX ainda não recuperados. Os cinco ZIPs originais e seu inventário estão preservados. |
| Documentação de execução | O [README da raiz](../../README.md), o [guia de desenvolvimento](../development.md) e partes do [README de infraestrutura](../../infra/README.md) ainda descrevem fases anteriores. |

Fontes: [contexto confirmado](../../PROJECT_CONTEXT.md), [roadmap](../../ROADMAP.md) e [inventário documental](../README.md).

## Execução de 13/12/2026

| Verificação | Resultado nesta execução |
| --- | --- |
| Vite para `apps/web` e `apps/landing` | Subiram em `http://127.0.0.1:5174` e `http://127.0.0.1:4180`. HTTP 200 no login, recuperação, Visão geral da demo e landing. |
| Chrome headless via Playwright | Renderizou os quatro títulos esperados nas rotas acima. O teste conferiu renderização, sem sessão real. |
| `npm.cmd --prefix apps/web run build` | Exit 0. Build do app em `apps/web/dist`. Entrada JS de 381,45 kB, 121,14 kB gzip. |
| `npm.cmd --prefix apps/landing run build` | Exit 0. Build e pré-render em `apps/landing/dist`. |
| `node_modules\.bin\tsc.CMD --noEmit` | Exit 0. |
| `node_modules\.bin\vitest.CMD run --maxWorkers=1` | 226 passaram e 1 falhou. O teste `html-shell.test.ts` procura palavras associadas a credenciais no script inicial e encontrou `password` no caminho público `forgot-password` usado para pré-carregar a foto. A falha observada está na expectativa textual do teste. |
| `npm.cmd run openapi:lint` | Exit 0. Sete contratos validados, com 20 avisos. |
| `powershell -NoProfile -ExecutionPolicy Bypass -File scripts/verify-foundation.ps1` | Exit 0, `REQUIRED: PASS`. |
| Docker Compose | `scripts/infra-up.ps1` terminou com exit 0 e PostgreSQL, Kafka, Keycloak e Mailpit saudáveis após inicializar o Docker Desktop. O discovery do realm `brasea` e a interface Mailpit responderam HTTP 200. |
| Serviços Java | Os scripts `run-*.ps1` recompilaram e iniciaram Gateway, Identity e Operations. Os três `/actuator/health` responderam `UP`. Flyway confirmou os esquemas existentes `identity` na V6 e `operations` na V7. |
| `scripts/kafka-smoke.ps1` | Exit 0. Publicou e consumiu uma mensagem sintética e removeu o tópico temporário. |
| `scripts/verify-auth-login.ps1` | Exit 0. Login com usuário sintético, sessão autenticada sem token na resposta, validação pelo Identity e logout com sessão encerrada. A recuperação por e-mail e os fluxos de Management ficaram fora deste ensaio. |

O volume usado já continha Operations na V7. O diretório de build ignorado pelo Git também tinha cópias das migrations V5–V7, enquanto a árvore versionada desta branch vai até a V4. O health do Operations comprova a subida nesse ambiente reutilizado. Ainda falta validar a branch com artefatos e banco isolados e executar os fluxos operacionais de ponta a ponta após a integração das branches.

Usei os binários instalados no workspace com Node 24.16.0. O `pnpm` estava fora do PATH e o Corepack recebeu `EPERM` ao acessar seu cache de usuário. A porta 5174 foi usada para a primeira inspeção do frontend. O ensaio de login usou outra instância do Vite na porta canônica 5173, iniciada com `--bypass-lock` enquanto a primeira estava ativa.

```powershell
.\node_modules\.bin\vite.CMD apps/web --host 127.0.0.1 --port 5174 --strictPort
.\node_modules\.bin\vite.CMD apps/landing --host 127.0.0.1 --port 4180 --strictPort
```

Para a execução integrada, os scripts versionados cobrem credenciais locais (`local-secrets.ps1`), Compose (`infra-up.ps1`), provisionamento (`provision-keycloak.ps1` e `provision-operations-auth.ps1`) e os três processos no host (`run-identity.ps1`, `run-gateway.ps1` e `run-operations.ps1`, em terminais próprios). O Vite do fluxo integrado usa `http://localhost:5173`, o Gateway `127.0.0.1:8080` e o Keycloak `http://localhost:8180`. Consulte o [guia do realm](../../infra/keycloak/README.md) e a [infraestrutura local](../../infra/README.md) para portas, provisionamento e variáveis esperadas.
