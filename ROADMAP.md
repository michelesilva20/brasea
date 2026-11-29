# BRASEA — Roadmap de execução

Sequência da Software Architecture Bible, sem reabrir a concepção.

1. Fundação: monorepo, instruções, contexto e documentação. Importar e confrontar Starter e kits originais assim que disponíveis; recuperar Product Bible, PRD, Decision Log integral e especificações AI já aprovadas.
2. Validar build e compatibilidade dos BOMs; preparar ambiente local PostgreSQL, Keycloak e Kafka; confirmar contratos OpenAPI 3.1, eventos versionados e fronteiras.
3. Primeira fatia vertical: login → organização/unidade → catálogo/receita → estoque → pedido confirmado e reserva atômica → Outbox/Kafka → comanda. Sem confirmação offline.
4. Início do preparo: coordenação START_PENDING, autorização e consumo em Operations, confirmação em Production; resolver cancelamento concorrente. Depois conclusão e entrega.
5. Analytics com projeções, sem autorização de transações por projeção.
6. Bloom com dados autorizados, evidências, previsões com incerteza e propostas sujeitas à revisão humana, conforme decisões AI recuperadas.
7. Gates: isolamento tenant/unidade, concorrência/rollback, idempotência/replay, recuperação SSE, revogação, autorização de ferramentas, acessibilidade e regressão visual, backups/restauração e rollback.

Não há datas de entrega confirmadas. A aprovação documental não homologa produção.


## Incrementos de entrega (BRASEA-ENG-001)
| # | Incremento | Responsável | Dependências | Status real |
|---|---|---|---|---|
| 1 | Engineering Foundation (ENG-001) | Cursor | — | Concluída com limitações; encerramento ENG-001-FIX aplicado |
| 2 | Authentication Creative Direction (CRE-001) | ChatGPT | 1 | Entregue (referência criativa) |
| 3 | Frontend & Design System Foundation + Authentication Experience (ENG-002, absorve o antigo ENG-003) | Cursor | 2 | Implementada localmente (somente interface); aguarda Creative QA e homologação dos tokens derivados |
| 4 | Refinamento visual da autenticação (se solicitado pelo Creative QA) | ChatGPT/Cursor | 3 | Não iniciada |
| 5 | Identity Integration (ENG-004) | Cursor | 4; Maven instalado | Não iniciada |
| 6 | Intelligent Workspace (CRE-002/ENG-005) | ChatGPT/Cursor | 5 | Não iniciada |
| 7 | Management Platform | Cursor | 6 | Não iniciada |
| 8 | POS & Kitchen | Cursor | 7 | Não iniciada |
| 9 | Bloom Intelligence | Cursor | 8; DEC-064 | Não iniciada |
| 10 | Landing Page | ChatGPT/Cursor | 3 | Não iniciada |
| 11 | Quality & Launch | Cursor | 1–10 | Não iniciada |
| 12 | Portfolio Experience | ChatGPT/Cursor | 11 | Não iniciada |
Objetivo, escopo e critério de conclusão de cada incremento serão definidos na missão correspondente. Ordem refinável por dependências técnicas.
