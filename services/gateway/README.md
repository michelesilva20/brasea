# Gateway

Entrada HTTP da BRASEA. O processo é reativo (Spring Cloud Gateway Server WebFlux) e não executa regra de negócio, não acessa banco e não autentica usuários.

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

O processo escuta somente em `127.0.0.1:8080`. O destino do identity-service vem de `brasea.gateway.identity-base-url` e precisa ser `127.0.0.1` ou `localhost`.

## Superfície

Públicos, apenas GET:

- `/actuator/health`
- `/actuator/health/liveness`
- `/actuator/health/readiness`

A liveness não depende do identity-service. O Actuator expõe somente `health`.

A única rota encaminhada é `GET /api/v1/identity/foundation`, reescrita para `/actuator/health` do identity-service. Ela exige autenticação. Até a ENG-008 não há login, então uma chamada anônima recebe 401. Não há proxy para operations, production, analytics, bloom nem para o Actuator completo do identity-service.

## Segurança transitória

A política é negar por padrão. CSRF permanece ativo. Não há usuário gerado, senha padrão nem token de teste no runtime. Headers de organização, unidade, usuário, autorização, cookie e forwarded enviados pelo cliente são removidos antes do encaminhamento.

CORS aceita somente `http://localhost:5173` e `http://127.0.0.1:5173`, com credenciais, e apenas em `/api/**`. O navegador local deve usar o proxy `/api` do Vite, na mesma origem.

Erros usam `application/problem+json`. Timeouts locais do cliente HTTP: conexão de 2 segundos e resposta de 10 segundos. Não há retry automático, circuit breaker nem rate limit.

## Verificação

```powershell
.\scripts\verify-gateway.ps1
```

O teste que conversa com o identity-service já em execução fica desligado por padrão. Para executá-lo, suba o identity-service e defina `BRASEA_GATEWAY_LIVE=true`.
