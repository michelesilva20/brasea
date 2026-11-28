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
| # | Incremento | Respons�vel | Depend�ncias | Status real |
|---|---|---|---|---|
| 1 | Engineering Foundation (ENG-001) | Cursor | � | Conclu�da com limita��es (ver relat�rio) |
| 2 | Authentication Creative Direction (CRE-001) | ChatGPT | 1 | N�o iniciada |
| 3 | Frontend & Design System Foundation (ENG-002) | Cursor | 2 | N�o iniciada |
| 4 | Authentication Experience (ENG-003) | Cursor | 2, 3 | N�o iniciada |
| 5 | Identity Integration (ENG-004) | Cursor | 4; Maven instalado | N�o iniciada |
| 6 | Intelligent Workspace (CRE-002/ENG-005) | ChatGPT/Cursor | 5 | N�o iniciada |
| 7 | Management Platform | Cursor | 6 | N�o iniciada |
| 8 | POS & Kitchen | Cursor | 7 | N�o iniciada |
| 9 | Bloom Intelligence | Cursor | 8; DEC-064 | N�o iniciada |
| 10 | Landing Page | ChatGPT/Cursor | 3 | N�o iniciada |
| 11 | Quality & Launch | Cursor | 1�10 | N�o iniciada |
| 12 | Portfolio Experience | ChatGPT/Cursor | 11 | N�o iniciada |
Objetivo, escopo e crit�rio de conclus�o de cada incremento ser�o definidos na miss�o correspondente. Ordem refin�vel por depend�ncias t�cnicas.
