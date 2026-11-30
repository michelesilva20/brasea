# BRASEA — Roadmap de engenharia

Atualizado em 29/11/2026, na missão BRASEA-ENG-007. A concepção homologada não é reaberta. Não há datas confirmadas. Demonstrações de interface, a fundação do identity-service e a fundação do gateway não contam como operação de negócio concluída.

## Frentes

| # | Frente | Estado real |
|---|---|---|
| 1 | Engineering & Visual Foundation | ENG-001 concluída com limitações. ENG-002 entregou a fundação frontend e a autenticação somente interface. ENG-004 consolida o Design System. ENG-005 entrega a casca navegável da pré-visualização. ENG-006 entrega a fundação local de infraestrutura e o identity-service técnico. ENG-007 entrega a fundação do gateway e a fronteira técnica do BFF. |
| 2 | Identity & Workspace | Acesso e casca navegável existem como interface. O identity-service sobe, migra o schema e expõe health, com roles de migration e runtime separadas. O gateway é a entrada HTTP e nega por padrão. Sem realm, sessão, login ou API de identidade. A Visão geral em `/preview/workspace` usa dados de exemplo. Os outros destinos `/preview` só informam indisponibilidade. |
| 3 | Management & Operational Core | Não iniciada. As rotas de gestão da pré-visualização não implementam produtos, estoque, receitas ou pedidos. |
| 4 | Connected Operations | Não iniciada. Sem reserva atômica, Outbox ou coordenação de preparo. |
| 5 | Analytics | Não iniciada. Os gráficos da Visão geral são estáticos. |
| 6 | Bloom AI Engineering | Não iniciada. DEC-064 pendente. O painel Bloom da pré-visualização não chama modelo nem ferramenta. |
| 7 | Commercial Experience | Não iniciada. Sem landing. |
| 8 | Quality, Security & Launch | Verificações locais da fundação e do frontend. Sem deploy, sem CI executada nesta missão como publicação. |
| 9 | Portfolio Experience | Não iniciada. |

## Próximas missões

A ENG-007 está concluída localmente, só como fundação do gateway e da fronteira BFF. A próxima não foi iniciada.

- ENG-008 — Keycloak & Authentication Integration.

## Registro anterior

A sequência da Software Architecture Bible permanece: fundação, contratos, fatia vertical do pedido, preparo, analytics, Bloom e gates de tenant, concorrência, idempotência, acessibilidade e rollback. O incremento antigo chamado "Identity Integration (ENG-004)" foi substituído por esta missão de Design System; a integração de identidade passa a ser ENG-008.
