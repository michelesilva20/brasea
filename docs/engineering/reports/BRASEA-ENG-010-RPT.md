# BRASEA-ENG-010 — relatório parcial

Status: em verificação. A implementação está na branch e os testes citados abaixo passaram. A missão não está encerrada. Não houve push, merge nem deploy.

## Branch

- Origem: `feat/eng-009-identity-domain`.
- Commit-base: `38993ec`.
- Branch: `feat/eng-010-organizations-business-units`.
- Remote: `https://github.com/michelesilva20/brasea.git`, sem push. `origin/main` permanece em `8ff0bd7`.

Commits desta missão:

- `bc438f2` fix(identity): evitar auditoria de perfil sem mudanca
- `e2d3b02` feat(contracts): definir a API de organizacao e unidade
- `030ff11` feat(identity): criar organizacao, unidade e vinculo de proprietario
- `bee8b55` feat(gateway): expor rotas protegidas de organizacao e unidade
- `91cbbe2` feat(web): integrar onboarding e contexto empresarial autorizado

## Domínio

Organization, BusinessUnit e Membership OWNER vivem no identity-service, em pacotes hexagonais. O domínio não usa Spring nem JPA. O perfil global não recebe `organization_id`. Uma pessoa pode ter mais de um vínculo. O segmento inicial é decisão técnica, porque a enumeração do Product Bible e do PRD não foi recuperada: RESTAURANT, BURGER_SHOP, PIZZERIA, CAFE, BAKERY, BAR, FOOD_TRUCK, DELIVERY_ONLY e OTHER. País ISO 3166, moeda ISO 4217 e fuso IANA. O deslocamento numérico é recusado. Não há CNPJ, plano nem cobrança.

## Persistência e RLS

`V4__create_organizations` cria organizations, memberships, business_units, organization_audit e idempotency_records. V1–V3 não mudaram. `identity_app` não tem BYPASSRLS, DDL, UPDATE ou DELETE de auditoria. RLS está habilitado e forçado. O contexto é `set_config(..., true)`, válido só na transação. A inserção inicial usa o marcador `brasea.bootstrap=organization`, limitado ao onboarding. A leitura de membership não consulta organização, para não criar dependência circular. Sem contexto, a consulta não devolve linha.

O volume local `brasea_identity` ainda não recebeu a V4. Ela foi aplicada nos bancos limpos do Testcontainers.

## Onboarding e idempotência

`CreateOrganizationWithFirstUnit` cria organização, membership OWNER e primeira unidade na mesma transação, com auditoria. A chave `Idempotency-Key` tem de 16 a 80 caracteres, fica presa ao perfil e à operação, e guarda o hash SHA-256 do conteúdo canônico. A mesma chave e o mesmo conteúdo devolvem o resultado original. Conteúdo diferente responde 409 `IDEMPOTENCY_CONFLICT`. Não há mapa em memória. A retenção não tem expurgo nesta missão. Falha de validação não grava sucesso.

A criação exige perfil ACTIVE e `brasea.identity.organization-creation-enabled`. O padrão do arquivo base é falso. `local` e `test` ligam a flag.

## Autorização

Somente OWNER ativo da organização consultada altera ou lista os recursos. Organização ou unidade de outro perfil responde 404, sem revelar o recurso. Perfil suspenso recebe 403 `PROFILE_SUSPENDED`. Campos fora do contrato, inclusive dono e papel, recebem 400. `If-Match` ausente responde 428. Versão antiga responde 412. Atualização sem mudança não grava auditoria.

## Gateway e frontend

A rota `identity-organizations` só existe com OIDC ligado e usa TokenRelay nos quatro caminhos implementados. O cookie de sessão continua na lista de cabeçalhos removidos. CSRF do gateway recusou POST sem token. O frontend usa o Wizard existente em `/app/onboarding`, seletores reais e as páginas de empresa e unidades. A preferência de contexto fica em `localStorage` e é revalidada. O preview não consome a API autenticada.

## Testes executados

- Identity, um processo Maven: `OrganizationDomainTest`, `OrganizationIT`, `IdentityFoundationIT` e `UserProfileIT`. 15 testes, 0 falhas, BUILD SUCCESS. A corrida de idempotência gerou a violação única esperada e terminou com uma organização.
- Gateway: `GatewayFoundationTest`, 9 testes, 0 falhas, BUILD SUCCESS.
- `pnpm typecheck`: sem erros.
- Vitest: conta, sessão e onboarding, 17/17.

Não executados nesta sessão: `mvnw verify` integral dos dois serviços, `pnpm lint` da árvore inteira, `pnpm test` completo, `pnpm test:e2e`, build, Storybook, Redocly, ArchUnit, axe, Creative QA e o E2E com duas contas Keycloak no navegador.

## Critérios

| Critério | Estado |
|---|---|
| CA-001 a CA-012 | PASS |
| CA-013 a CA-035 | PASS no Testcontainers, com a role `identity_app` |
| CA-036 | PASS para POST sem CSRF; o token trocado continua coberto no logout |
| CA-037 | BLOCKED no fluxo ao vivo desta rota |
| CA-038 | PASS, contrato escrito |
| CA-039 | BLOCKED, Redocly não executado nesta sessão |
| CA-040 e CA-041 | PASS nos problemas exercitados pelo `OrganizationIT` |
| CA-042 | PASS na rota declarada; o relay ao vivo não foi repetido |
| CA-043 a CA-053 | PASS na suíte Vitest citada, sem navegador real |
| CA-054 a CA-057 | BLOCKED, sem captura nem axe desta missão |
| CA-058 a CA-060 | PASS nos testes citados |
| CA-061 | PASS parcial: 17 testes de frontend, não a suíte inteira |
| CA-062 a CA-064 | BLOCKED, sem E2E de navegador nem segunda conta Keycloak |
| CA-065 a CA-068 | BLOCKED |
| CA-069 e CA-070 | PASS, contexto e roadmap atualizados como missão em verificação |
| CA-071 | PASS, nenhum segredo novo versionado |
| CA-072 e CA-073 | PASS, sem push, merge ou deploy |
| CA-074 | PASS como relatório parcial, não como encerramento |

O isolamento entre organizações foi exercido no PostgreSQL real do teste, não apenas escondido na interface. A missão continua aberta até o E2E com duas identidades e a verificação integral.

## Limitações

Não há RBAC, convite, transferência de propriedade, exclusão, cobrança nem evento Kafka. A ENG-011 permanece a próxima missão. A fotografia sem licença confirmada e o PNG de costela não rastreado continuam fora do versionamento de produto.
