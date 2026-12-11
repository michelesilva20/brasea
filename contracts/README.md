# Contratos

A fundação Contract-First começa aqui. Os arquivos descrevem somente o que está implementado.

- `openapi/identity.v1.yaml` — perfil, organizações, unidades, membros e contexto empresarial do navegador.
- `openapi/identity-internal.v1.yaml` — decisão interna de autorização entre serviços; não é exposta pelo gateway.
- `openapi/operations.v1.yaml` — fundação do operations-service e diagnóstico transitório de contexto autorizado.
- `openapi/catalog.v1.yaml` — produtos e categorias do catálogo da organização (ENG-014): paginação, busca, filtros, ordenação controlada, Idempotency-Key, If-Match/ETag e Problem Details.
- `openapi/ingredients.v1.yaml` — ingredientes, categorias de ingredientes e unidades de medida (ENG-015): dimensões MASS/VOLUME/COUNT, unidades MG/G/KG/ML/L/UNIT, paginação, busca, filtros, Idempotency-Key, If-Match/ETag e Problem Details.
- `openapi/inventory.v1.yaml` — saldo por unidade e livro imutável de movimentações (ENG-016).
- `openapi/costs.v1.yaml` — custos (ENG-018): custo por ingrediente com histórico imutável, resumo e custo calculado das fichas (publicada ou rascunho), com valores em texto decimal, Idempotency-Key no registro e Problem Details.
- `openapi/menu.v1.yaml` — cardápio por unidade (ENG-019): seções = categorias do catálogo com ordem da unidade, itens com preço efetivo calculado no servidor (preço da unidade ou do catálogo), disponibilidade manual, candidatos à inclusão, resumo, presença do produto nas unidades, Idempotency-Key, If-Match/ETag e Problem Details. `costs.v1.yaml` ganhou `GET …/menu-item-costs?unitId=` (custo por porção e margem sobre o preço efetivo).
- `openapi/recipes.v1.yaml` — fichas técnicas da organização (ENG-017): rascunho editável (`PUT …/draft`), versões publicadas imutáveis e numeradas, histórico, resumo, vínculo opcional com produto, quantidades em decimal exato, Idempotency-Key, If-Match/ETag e Problem Details.
- `openapi/gateway.v1.yaml` — health do gateway, sessão, OIDC, encaminhamentos de identity e `GET /api/v1/operations/context`.
- `openapi/common/problem-details.yaml` — formato de erro `application/problem+json`.

Não há contratos de events ou pedidos. A resposta de sessão não inclui token OAuth.

Validação com Redocly CLI 2.14.0:

```powershell
pnpm openapi:lint
```

Convenções: JSON, correlation id seguro, erros no RFC 9457, e nenhum header de organização ou unidade enviado pelo navegador como prova de autorização.
