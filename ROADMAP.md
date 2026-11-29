# BRASEA — Roadmap de engenharia

Atualizado em 29/11/2026, na missão BRASEA-ENG-004. A concepção homologada não é reaberta. Não há datas confirmadas. Demonstrações de interface não contam como operação concluída.

## Frentes

| # | Frente | Estado real |
|---|---|---|
| 1 | Engineering & Visual Foundation | ENG-001 concluída com limitações. ENG-002 entregou a fundação frontend e a autenticação somente interface. ENG-004 consolida o Design System da plataforma sobre o visual aprovado. |
| 2 | Identity & Workspace | Acesso e casca visual existem como interface. Sem Keycloak, sessão, BFF ou rotas protegidas. A Visão geral em `/preview/workspace` usa dados de exemplo. |
| 3 | Management & Operational Core | Não iniciada. Produtos, estoque, receitas e pedidos não estão implementados. |
| 4 | Connected Operations | Não iniciada. Sem reserva atômica, Outbox ou coordenação de preparo. |
| 5 | Analytics | Não iniciada. Os gráficos da Visão geral são estáticos. |
| 6 | Bloom AI Engineering | Não iniciada. DEC-064 pendente. O painel Bloom da pré-visualização não chama modelo nem ferramenta. |
| 7 | Commercial Experience | Não iniciada. Sem landing. |
| 8 | Quality, Security & Launch | Verificações locais da fundação e do frontend. Sem deploy, sem CI executada nesta missão como publicação. |
| 9 | Portfolio Experience | Não iniciada. |

## Próximas missões

Não iniciadas. Não fazem parte de ENG-004.

- ENG-005 — Global Navigation & Application Shell.
- ENG-006 — Local Infrastructure & Maven Foundation.
- ENG-007 — Spring Cloud Gateway & BFF.
- ENG-008 — Keycloak & Authentication Integration.

## Registro anterior

A sequência da Software Architecture Bible permanece: fundação, contratos, fatia vertical do pedido, preparo, analytics, Bloom e gates de tenant, concorrência, idempotência, acessibilidade e rollback. O incremento antigo chamado "Identity Integration (ENG-004)" foi substituído por esta missão de Design System; a integração de identidade passa a ser ENG-008.
