# MISSÃO BRASEA-ENG-018 — Recipe Cost (custo de ingredientes e fichas técnicas)

> **Status: regras de custo confirmadas pela proprietária em 10/12/2026**, com "ok" à lista de 7 regras no chat do projeto, incluindo o fator de correção fora do escopo. Preparada em 10/12/2026 a partir dos documentos do repositório, no formato da ENG-017, depois do pedido "prossiga com o roadmap". As propostas C1 a C10 (seção 18) são do agente: nenhum documento recuperado define como o custo é calculado. A lista confirmada resume C1 e C3 a C8 e a exclusão de custos indiretos (C10). Os detalhes que ela não citava (C2: só BRL e zero permitido; C9: ingrediente arquivado; C10: custo único para todas as unidades) seguem a opção recomendada. A implementação fica numa branch sem merge. Product Bible e PRD não foram recuperados.

## 1. Missão

Entregar o custo no operations-service: custo de referência por ingrediente, com histórico imutável, e custo calculado da ficha técnica (total, por item e por unidade de rendimento), com a comparação com o preço base do produto vinculado. Isolamento por organização, autorização própria, idempotência e interface no Management autenticado.

Fontes:
- `ROADMAP.md`: ENG-018 = custo, depois de receitas (ENG-017) e antes de cardápio (ENG-019) e pedidos (ENG-020).
- ENG-017, P5: "Fator de correção/perda fora (avaliar na ENG-018)".
- ENG-016: movimentações de estoque não têm valor; a entrada (`RECEIPT`) não registra preço de compra.
- `AGENTS.md`: valores monetários em decimal; preço e versão da receita preservados no pedido (ENG-020).

## 2. Modo e regras gerais

- EXECUTION, seguindo `AGENTS.md`, `PROJECT_CONTEXT.md`, `CURRENT_STATE.md` e `.cursor/rules/`.
- Push da branch e PR para `main`; **sem merge nem deploy** sem nova autorização.
- Preservar arquivos não rastreados e volumes Docker. Não alterar migrations aplicadas (operations V1–V5).
- Sem atualização de dependências. Commits incrementais em Conventional Commits; diff e segredos revisados antes de cada um.

## 3. Preflight

1. Base empilhada: `claude/project-thread-e2mf57` em `f1abfd7` (ENG-017, PR 4 aberto, sem merge). O PR desta missão mostra também os commits da ENG-017 até o PR 4 entrar em `main`.
2. Branch: `claude/project-thread-nn3uv4` (nome autorizado para push nesta thread).
3. Cuidados desta máquina: `JAVA_TOOL_OPTIONS` (AF_UNIX), portas 5173/4173, sockets antigos do Docker, CRLF no `format:check`.

## 4. Fronteiras de domínio

- Novo módulo `dev.emilabs.brasea.operations.costing` (hexagonal), mesmo banco e transação. Sem novo serviço.
- Depende de `foundation` e da interface nomeada `measurement` de `ingredients`. Fichas, ingredientes e produtos são lidos por SQL no próprio adapter, sob RLS, só com SELECT (mesmo padrão de `recipes`). Nenhum módulo depende de `costing`. Verificar com Modulith e ArchUnit.
- Fora: cardápio (ENG-019), pedido, reserva e consumo (ENG-020), compras e fornecedores.

## 5. Modelo de domínio

### 5.1 Custo de referência do ingrediente
- "Paguei **R$ 28,90** por **5 kg**": valor em BRL + quantidade + unidade da dimensão do ingrediente (C1, C2).
- Valor de 0,00 a 999.999,99, com até 2 casas; mais casas são recusadas. Zero é permitido (água, por exemplo), para que a ficha possa ficar completa.
- Quantidade positiva, até 6 casas, convertida exatamente para a canônica; COUNT só inteiro.
- Cada registro é uma entrada nova e numerada (1, 2, 3…). A última vale. Nada é editado nem excluído; corrigir é registrar de novo (C3).
- Ingrediente arquivado não recebe custo novo (409 `INGREDIENT_ARCHIVED`); o último continua valendo para as fichas que o usam (C9).

### 5.2 Custo da ficha
- Calculado na leitura com os custos vigentes; nada é gravado na ficha nem nas versões (C4).
- Item = quantidade canônica × valor ÷ quantidade canônica de referência. Soma em fração exata, sem arredondamento intermediário; arredondamento HALF_UP só na apresentação: total e custo por porção ou unidade com 2 casas; item, unidade base e rendimento em massa ou volume com 4.
- Custo por unidade de rendimento = total exato ÷ rendimento.
- Cobertura: `COMPLETE`, `INCOMPLETE` (falta custo de algum item) ou `EMPTY`. Incompleta: `total` nulo e lista do que falta. Nenhum valor parcial sai da API nem aparece na tela (C5).

### 5.3 Comparação com o preço
- Só com produto vinculado e rendimento em porções ou unidades: uma venda = uma porção ou unidade (C8).
- Custo sobre o preço (%) com 2 casas e margem bruta em BRL com 2 casas. Só leitura; não sugere preço.

## 6. Persistência

- `V6__ingredient_costs.sql`; V1–V5 intactas.
- `ingredient_costs` (livro imutável: só SELECT e INSERT) e `costing_idempotency`.
- FK composta para `ingredients` na mesma organização. `CHECK` de valor, moeda, quantidade e conversão canônica. Gatilho de ingrediente ativo e unidade compatível.
- O próprio livro é a trilha de auditoria (quem, quando, correlação), como em `stock_movements`.

## 7. RLS e grants

RLS `ENABLE` + `FORCE`. Leitura exige `costs.read` ou `costs.manage` no contexto, porque custo é dado sensível; escrita exige `costs.manage`. Sem UPDATE nem DELETE no livro. Teste direto com o papel de runtime.

## 8. Autorização (C7)

Matriz técnica `2026.12.10`: `costs.read` para OWNER e MANAGER; `costs.manage` só OWNER. KITCHEN e CASHIER sem custo. `recipes.read` não dá acesso a custo.

## 9. Contratos (antes da implementação)

`contracts/openapi/costs.v1.yaml`, no `pnpm openapi:lint`:
- `GET …/ingredient-costs` (página, busca, status, cobertura, ordenação) e `GET …/ingredient-costs/summary`;
- `GET …/ingredient-costs/{ingredientId}/entries` (histórico) e `POST` no mesmo caminho (Idempotency-Key);
- `GET …/recipe-costs` (fichas ativas publicadas) e `GET …/recipe-costs/{recipeId}?content=PUBLISHED|DRAFT`.
- Erros problem+json: `INGREDIENT_NOT_FOUND`, `INGREDIENT_ARCHIVED`, `INVALID_AMOUNT`, `INVALID_QUANTITY`, `INCOMPATIBLE_UNIT`, `RECIPE_NOT_FOUND`, `RECIPE_VERSION_NOT_FOUND`, `COST_CONFLICT`, `COST_VALIDATION_FAILED`, `INVALID_QUERY`, `IDEMPOTENCY_*`, `ACCESS_DENIED`, `IDENTITY_UNAVAILABLE`.

## 10. Gateway

Rotas explícitas por método (`operations-costs-read`, `-write`), TokenRelay e CSRF na escrita; testes de rota e CSRF.

## 11. Interface

- `/app/management/costs`: custo dos ingredientes, com indicadores reais, busca, filtros, registro e histórico.
- `/app/management/costs/recipes`: custo das fichas publicadas, com custo por porção, preço, custo sobre o preço e margem.
- Painel "Custo" na ficha técnica, só com `costs.read`, para a versão publicada ou o rascunho salvo.
- Navegação, catálogo do workspace e Command Palette só com `costs.read`. Valores como texto decimal; nenhum cálculo no navegador.

## 12. Testes

- Domínio: fração exata, arredondamento, custo zero, cobertura, rendimento, comparação com preço.
- `CostingIT` (Testcontainers, `operations_app`): migração e privilégios; upgrade V5→V6; registro e histórico; custo da ficha publicada e do rascunho; incompleta; ingrediente arquivado; idempotência; papéis; isolamento; RLS direto; Identity indisponível.
- Arquitetura, Identity, gateway e Vitest. Regressão completa.

## 13. E2E

A proprietária testa manualmente (instrução de 09/12/2026). Rodar a suíte Playwright sem backend se for viável nesta máquina; E2E ao vivo fica NOT EXECUTED.

## 14. Quality Gate (sequencial, registrar exit codes)

1. `.\mvnw.cmd -B verify` em operations, identity e gateway.
2. `pnpm typecheck`, `pnpm lint`, `pnpm format:check` (registrar CRLF), `pnpm tokens:check`, `pnpm openapi:lint`.
3. `pnpm exec vitest run --maxWorkers=1`.
4. `pnpm build` e `pnpm build-storybook`.
5. `scripts/verify-foundation.ps1`.

## 15. Critérios de aceitação

| ID | Critério |
|---|---|
| CA-01 | Branch empilhada na ENG-017, explícita no PR |
| CA-02 | Módulo `costing` hexagonal, Modulith e ArchUnit |
| CA-03 | Cálculo em decimal exato, sem float, arredondamento só na apresentação |
| CA-04 | Histórico de custo imutável (domínio e banco) |
| CA-05 | Ficha incompleta nunca mostra total |
| CA-06 | V6 com RLS ENABLE+FORCE e grants mínimos; V1–V5 intactas |
| CA-07 | Idempotência e trilha de quem registrou |
| CA-08 | `costs.read` e `costs.manage` na nova matriz; cozinha e caixa sem custo |
| CA-09 | Isolamento entre organizações |
| CA-10 | Contrato antes da implementação; rotas no gateway |
| CA-11 | UI com estados, claro/escuro, responsiva |
| CA-12 | Quality Gate com exit codes |
| CA-13 | Sem fator de perda, sub-receita, custo indireto, compras, cardápio, Kafka ou novo serviço |

## 16. Relatório

`docs/engineering/reports/BRASEA-ENG-018-RPT.md`. Atualizar `CURRENT_STATE.md`, `ROADMAP.md`, `contracts/README.md` e READMEs dos serviços.

## 17. Restrições

Sem dados fictícios; sem float; sem ampliar permissões além da C7; sem sugestão de preço.

## 18. Propostas para a proprietária

- **C1** O custo do ingrediente é informado à mão (valor pago por uma quantidade), não calculado pelas entradas de estoque, que não têm valor hoje.
- **C2** Só BRL, valor com 2 casas; zero permitido.
- **C3** Histórico imutável; vale o último registro. Sem data retroativa.
- **C4** Custo da ficha calculado com os custos vigentes. O valor histórico só será preservado no pedido (ENG-020).
- **C5** Ficha com item sem custo aparece como incompleta, sem total.
- **C6** Fator de correção/perda continua fora: mudaria o conteúdo das versões publicadas e merece missão própria. Até lá, a quantidade da ficha deve ser a quantidade comprada (bruta).
- **C7** `costs.read` para OWNER e MANAGER; `costs.manage` só OWNER; cozinha e caixa sem custo.
- **C8** Na comparação com o preço, uma venda do produto = uma porção (ou unidade) da ficha.
- **C9** Ingrediente arquivado não recebe custo novo; o último continua valendo.
- **C10** Custo da organização, igual para todas as unidades. Sem mão de obra, energia, embalagem ou imposto.
