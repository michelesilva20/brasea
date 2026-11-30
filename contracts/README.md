# Contratos

A fundação Contract-First começa aqui. Os arquivos descrevem somente o que o gateway implementa hoje.

- `openapi/gateway.v1.yaml` — health do gateway, a sonda `GET /api/v1/identity/foundation`, a sessão `GET /api/v1/auth/session`, o logout `POST /api/v1/auth/logout`, o início OIDC, o callback e `GET /api/v1/identity/whoami`.
- `openapi/common/problem-details.yaml` — formato de erro `application/problem+json`.

Não há contratos de events, organizações, pedidos ou permissões. A resposta de sessão não inclui token OAuth. Um linter OpenAPI integral não foi executado; os caminhos foram exercitados no ambiente local.

Convenções desta fundação: JSON, UUID no correlation id quando o gateway gera o valor, datas futuras em ISO 8601, erros no RFC 9457, e nenhum header de organização ou unidade enviado pelo navegador como prova de autorização.
