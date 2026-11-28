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

