# Gateway

Entrada HTTP da BRASEA. O processo é reativo (Spring Cloud Gateway Server WebFlux), não executa regra de negócio e não acessa banco. No perfil local ele é o cliente confidencial OIDC do Keycloak.

## Versões

- Java 25.
- Spring Boot 4.2.0.
- Spring Cloud 2026.0.0.
- Spring Cloud Gateway 5.1.0, starter `spring-cloud-starter-gateway-server-webflux`.
- Maven Wrapper 3.3.4, distribuição Apache Maven 3.10.2.

O build é independente do `identity-service`.

## Execução local

A ordem é infraestrutura, identity-service e então:

```powershell
.\scripts\run-gateway.ps1
```

O processo escuta somente em `127.0.0.1:8080`. Os destinos do identity-service e do operations-service vêm de `brasea.gateway.identity-base-url` e `brasea.gateway.operations-base-url` e precisam ser `127.0.0.1` ou `localhost`.

## Superfície

Públicos, apenas GET:

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`

A liveness não depende do identity-service. O Actuator expõe somente `health`.

`GET /api/v1/auth/session` é público e informa se há sessão, sem token. `POST /api/v1/auth/logout` exige CSRF e encerra a sessão local, propagando o logout ao Keycloak quando o cliente OIDC está ativo. O navegador inicia o fluxo em `GET /oauth2/authorization/keycloak`. O callback fixo é `http://localhost:5173/login/oauth2/code/keycloak`.

`GET /api/v1/identity/foundation` continua sendo a sonda do health e exige sessão. `GET /api/v1/identity/whoami`, apenas com OIDC ligado, encaminha o access token da sessão. Com OIDC ligado, `GET`, `PUT` e `PATCH` de `/api/v1/identity/profiles/me` também usam TokenRelay. O mesmo vale para organizações, unidades, contexto (`.../context` e `.../units/{unitId}/context`) e membros. `POST` e `PATCH` exigem CSRF. `If-Match` e `Idempotency-Key` são permitidos no CORS. Cabeçalhos de identidade vindos do navegador são removidos antes e não autorizam a operação. Com OIDC ligado, `GET /api/v1/operations/context` faz TokenRelay para o operations-service. Desde a ENG-014, o catálogo tem rotas explícitas por método (GET lista, item e resumo; POST criação, arquivar e reativar; PATCH item) em `/api/v1/operations/organizations/*/products`, `/categories` e `/catalog/summary`, com TokenRelay e CSRF. Desde a ENG-015, ingredientes seguem o mesmo padrão em `/api/v1/operations/organizations/*/ingredients`, `/ingredients/summary` e `/ingredient-categories`, sem rota de receitas, custos ou fornecedores. Desde a ENG-016, o estoque tem rotas explícitas: GET em `/api/v1/operations/organizations/*/inventory/balances`, `/balances/*`, `/summary` e `/movements`; POST em `/inventory/movements` e `/inventory/movements/*/reverse`, com TokenRelay e CSRF. Não há PATCH nem DELETE de estoque (livro imutável), nem rota de custo, lote, transferência, reserva ou consumo. Desde a ENG-017, fichas técnicas têm rotas explícitas por método em `/api/v1/operations/organizations/*/recipes`: GET na lista, `/summary`, `/*`, `/*/versions` e `/*/versions/*`; POST na criação, `/*/archive`, `/*/restore` e `/*/versions`; PATCH em `/*`; PUT em `/*/draft`; todas com TokenRelay e CSRF nas escritas. Não há DELETE de ficha. Desde a ENG-018, custos têm rotas explícitas em `/api/v1/operations/organizations/*`: GET em `/ingredient-costs`, `/ingredient-costs/summary`, `/ingredient-costs/*/entries`, `/recipe-costs` e `/recipe-costs/*`; POST só em `/ingredient-costs/*/entries`, com TokenRelay e CSRF. Não há PUT, PATCH nem DELETE de custo (histórico imutável). Desde a ENG-019, o cardápio por unidade tem rotas explícitas em `/api/v1/operations/organizations/*/units/*/menu`: GET no cardápio, `/summary` e `/candidates`; POST em `/items`, `/items/*/pause`, `/items/*/resume` e `/items/*/remove`; PATCH em `/items/*` (preço da unidade); PUT em `/order`; e GET em `/api/v1/operations/organizations/*/menu-placements`. O custo do cardápio é só leitura, em GET `/menu-item-costs`. Todas com TokenRelay e CSRF nas escritas. Não há DELETE de cardápio (remoção lógica) nem rota de pedidos ou POS. A API interna `POST /api/v1/identity/internal/authorization` não é publicada pelo gateway. Não há proxy genérico do prefixo identity, nem para production, analytics, bloom, nem para o Actuator completo dos serviços. A sessão não é autoridade sobre o vínculo: cada chamada protegida é reavaliada no servidor de destino.

A sessão local é em memória, com cookie `BRASEA_SESSION` HttpOnly e SameSite Lax. `Secure` fica desligado só no HTTP local. Isso não é sessão distribuída de produção.

## Segurança transitória

A política é negar por padrão. CSRF permanece ativo. Não há usuário gerado, senha padrão nem token de teste no runtime. Headers de organização, unidade, usuário, autorização, `Brasea-Actor-Token`, cookie e forwarded enviados pelo cliente são removidos antes do encaminhamento.

CORS aceita `http://localhost:5173`, `http://127.0.0.1:5173` e a origem de `brasea.gateway.public-base-url` (sem curingas), expõe `ETag`, com credenciais, e apenas em `/api/**`. O navegador local deve usar o proxy `/api` do Vite, na mesma origem.

Erros usam `application/problem+json`. Timeouts locais do cliente HTTP: conexão de 2 segundos e resposta de 10 segundos. Não há retry automático, circuit breaker nem rate limit.

## Verificação

```powershell
.\scripts\verify-gateway.ps1
```

O teste que conversa com o identity-service já em execução fica desligado por padrão. Para executá-lo, suba o identity-service e defina `BRASEA_GATEWAY_LIVE=true`.
