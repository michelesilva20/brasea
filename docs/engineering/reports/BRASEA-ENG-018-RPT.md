# BRASEA-ENG-018 — Recipe Cost (custo de ingredientes e fichas técnicas) — Relatório de execução

Data: 10/12/2026. Modo: EXECUTION. Workspace: `C:\projetos\brasea`.

## 1. Identificação

- Branch: `claude/project-thread-nn3uv4`, o único nome autorizado para push nesta thread (o pedido sugeria `feat/eng-018-recipe-cost`).
- **Empilhada na ENG-017**: parte de `origin/claude/project-thread-e2mf57` (`f1abfd7`, PR 4, aberto e sem merge). `main` está em `0771d0a`.
- Commits: `0b88367` (missão), `42d3474` (identity + contrato), `031c27f` (operations), `9b5aba1` (gateway), `feat(web)`, o ajuste de casas decimais e este relatório.
- Sem merge, sem deploy, sem push para `main`.

## 2. Regras de custo

A proprietária respondeu "ok" em 10/12/2026 à lista de 7 regras no chat do projeto: custo digitado à mão; histórico não editado; custo atual e receita incompleta sem total parcial; fator de correção fora; dono e gerente veem e só o dono registra; uma venda = uma porção; só ingredientes no custo.

A lista não citava três detalhes, que seguem a opção recomendada e podem mudar: só BRL com zero permitido (C2), ingrediente arquivado mantém o último custo e não recebe outro (C9), custo único para todas as unidades (C10).

## 3. Contrato e Identity

- `contracts/openapi/costs.v1.yaml`, escrito antes da implementação: `ingredient-costs` (lista, `/summary`, `/{id}/entries` GET e POST) e `recipe-costs` (lista e `/{id}?content=PUBLISHED|DRAFT`).
- Matriz `2026.12.10`: `costs.read` (OWNER e MANAGER) e `costs.manage` (OWNER). KITCHEN e CASHIER sem custo.

## 4. Backend

- Módulo `costing` (Spring Modulith, hexagonal). Depende só de `foundation` e da interface `measurement`. Fichas, ingredientes e produtos são lidos por SQL, só SELECT. Nenhum módulo depende dele (ArchUnit).
- `V6__ingredient_costs.sql`; V1–V5 intactas. `ingredient_costs` aceita só SELECT e INSERT. RLS ENABLE+FORCE: até a leitura exige `costs.read` ou `costs.manage` no contexto, então `recipes.read` não enxerga custo nem no banco. Gatilho de ingrediente ativo e unidade compatível.
- Soma em fração exata, com um único arredondamento HALF_UP na saída: total, porção/unidade, percentual e margem com 2 casas; item, unidade base e rendimento em massa ou volume com 4.
- Receita incompleta: total, custo por rendimento e comparação nulos. A API não devolve subtotal.

## 5. Gateway e interface

- `OperationsCostRoute`: GET e POST explícitos, TokenRelay, CSRF no POST, sem `**`, sem PUT, PATCH ou DELETE.
- `/app/management/costs` (ingredientes: indicadores, busca, filtros, registro e histórico) e `/app/management/costs/recipes` (porção, preço, custo sobre o preço e margem).
- Painel "Custo" na ficha técnica, só com `costs.read`, para a versão publicada ou o rascunho salvo.
- Navegação, catálogo do workspace e busca só com `costs.read`. Nenhum cálculo no navegador.

## 6. Quality Gate (10/12/2026)

| Comando | Exit | Evidência |
|---|---|---|
| `operations-service: mvnw.cmd -B verify` | 0 | 169 testes (CostingIT 12, CostingDomainTest 7, ArchUnit 28) |
| `identity-service: mvnw.cmd -B verify` | 0 | 38 testes |
| `gateway: mvnw.cmd -B verify` | 0 | 29 testes, 1 ignorado (`GatewayIdentityLiveIT`) |
| `pnpm typecheck`, `pnpm lint`, `pnpm tokens:check` | 0 | |
| `pnpm openapi:lint` | 0 | 22 avisos de licença ausente |
| `pnpm format:check` | 1 | 147 arquivos, só CRLF da cópia de trabalho |
| `prettier --check . --end-of-line auto` | 0 | |
| `pnpm exec vitest run --maxWorkers=1` | 0 | 33 arquivos, 256 testes |
| `pnpm build` e `pnpm build-storybook` | 0 | |
| `playwright test --trace off` (porta 4174, sem backend) | 0 | 66 testes; não cobrem as telas de custo |
| `scripts/verify-foundation.ps1` | 0 | REQUIRED: PASS |

- Conferência visual das três telas com respostas simuladas, em 1440 px claro e escuro e 390 px claro, sem rolagem horizontal da página.
- Playwright, Storybook e a conferência visual rodaram antes do último ajuste (casas decimais e rótulo "porção"). Depois dele foram repetidos: operations, typecheck, lint, OpenAPI, Vitest, build e Prettier.
- **E2E ao vivo: NOT EXECUTED.** A proprietária testa manualmente (instrução de 09/12/2026).

## 7. Falhas e correções

- A primeira passada do CostingIT falhou em 1 teste, que esperava o código de erro de unidade errado; corrigido o teste.
- A conferência visual mostrou "por porções" e valores com 6 casas; corrigidos no servidor e no rótulo.
- A suíte Playwright regravou capturas da ENG-002; foram restauradas e não entram no PR.

## 8. Riscos e limites

- R1. Sem fator de correção, a quantidade da ficha precisa ser a comprada (bruta). Quem digitar a quantidade limpa verá um custo menor que o real.
- R2. Registrar um custo muda na hora o custo de todas as receitas com o ingrediente. O valor da época da venda só será guardado no pedido (ENG-020).
- R3. Um arquivamento simultâneo pode passar entre a checagem do gatilho e o commit, como na ENG-017 (D8).
- R4. Dois registros simultâneos do mesmo ingrediente: o segundo recebe 409 `COST_CONFLICT` e precisa reenviar. Não há teste de concorrência para esse caso.
- R5. Os fluxos de custo não foram testados com Keycloak, gateway e serviços ligados juntos.

## 9. Segredos e Git

Diff revisado; nenhum segredo ou dado real. `infra/compose/.env` não foi lido. Arquivos não rastreados preservados.
