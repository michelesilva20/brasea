# Contratos

A fundação Contract-First começa aqui. Os arquivos descrevem somente o que o gateway implementa hoje.

- `openapi/gateway.v1.yaml` — health do gateway e a sonda técnica `GET /api/v1/identity/foundation`.
- `openapi/common/problem-details.yaml` — formato de erro `application/problem+json`.

Não há contratos de events, organizações, pedidos ou login. Esses caminhos não estão disponíveis. A autenticação OIDC fica para a ENG-008.

Convenções desta fundação: JSON, UUID no correlation id quando o gateway gera o valor, datas futuras em ISO 8601, erros no RFC 9457, e nenhum header de organização ou unidade enviado pelo navegador como prova de autorização.
