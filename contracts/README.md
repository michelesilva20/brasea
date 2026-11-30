# Contratos

A fundação Contract-First começa aqui. Os arquivos descrevem somente o que o gateway implementa hoje.

- `openapi/identity.v1.yaml` — perfil do usuário autenticado: consulta, provisionamento idempotente e atualização do nome.
- `openapi/gateway.v1.yaml` — health do gateway, a sonda `GET /api/v1/identity/foundation`, a sessão, o logout, o início OIDC, o callback, `GET /api/v1/identity/whoami` e o encaminhamento de `/api/v1/identity/profiles/me`.
- `openapi/common/problem-details.yaml` — formato de erro `application/problem+json`.

Não há contratos de events, organizações, pedidos ou permissões. A resposta de sessão não inclui token OAuth. A autenticação do perfil no identity-service é `accessToken` (bearer JWT). No gateway, os caminhos públicos declaram `security: []` e os protegidos usam o cookie `BRASEA_SESSION`.

Validação em 30/11/2026 com Redocly CLI 2.14.0, configuração recomendada, sem alterar o repositório para instalar o linter:

```powershell
redocly lint contracts/openapi/identity.v1.yaml contracts/openapi/gateway.v1.yaml
```

Os dois arquivos foram aceitos. Restaram 12 avisos da configuração recomendada (`info-license`, `operation-2xx-response` e `operation-4xx-response`) em caminhos que respondem 302 ou não publicam licença. Nenhum erro.

Convenções desta fundação: JSON, UUID no correlation id quando o gateway gera o valor, datas futuras em ISO 8601, erros no RFC 9457, e nenhum header de organização ou unidade enviado pelo navegador como prova de autorização.
