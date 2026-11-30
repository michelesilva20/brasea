# BRASEA — Roadmap de engenharia

Atualizado em 30/11/2026, com a ENG-010 concluída localmente. A V4, o onboarding real, o isolamento entre duas identidades, o ArchUnit no Java 25 e a suíte frontend integral foram exercidos. A concepção homologada não é reaberta. Não há datas confirmadas. Demonstrações de interface, a fundação dos serviços, a autenticação local, o perfil e a organização inicial não contam como operação de negócio concluída.

## Frentes

| # | Frente | Estado real |
|---|---|---|
| 1 | Engineering & Visual Foundation | ENG-001 concluída com limitações. ENG-002 entregou a fundação frontend e a autenticação somente interface. ENG-004 consolida o Design System. ENG-005 entrega a casca navegável da pré-visualização. ENG-006 entrega a fundação local de infraestrutura e o identity-service técnico. ENG-007 entrega a fundação do gateway e a fronteira técnica do BFF. ENG-008 entrega a primeira autenticação OIDC local. ENG-009 entrega o perfil de negócio persistido. |
| 2 | Identity & Workspace | O realm `brasea`, o cliente confidencial e a sessão do BFF existem no ambiente local. O identity-service valida o access token da audiência `brasea-identity`, persiste o perfil e, na ENG-010, passa a persistir organização, unidade e o vínculo OWNER com RLS. O RBAC completo não existe. A Visão geral em `/preview/workspace` continua com dados de exemplo, separada da sessão. |
| 3 | Management & Operational Core | Não iniciada. As rotas de gestão da pré-visualização não implementam produtos, estoque, receitas ou pedidos. |
| 4 | Connected Operations | Não iniciada. Sem reserva atômica, Outbox ou coordenação de preparo. |
| 5 | Analytics | Não iniciada. Os gráficos da Visão geral são estáticos. |
| 6 | Bloom AI Engineering | Não iniciada. DEC-064 pendente. O painel Bloom da pré-visualização não chama modelo nem ferramenta. |
| 7 | Commercial Experience | Não iniciada. Sem landing. |
| 8 | Quality, Security & Launch | Verificações locais da fundação e do frontend. Sem deploy, sem CI executada nesta missão como publicação. |
| 9 | Portfolio Experience | Não iniciada. |

## Próximas missões

A ENG-009 está concluída localmente. A ENG-010 está concluída localmente, com RBAC, convite, cobrança e evento Kafka ainda fora. A mensagem de recuperação da ENG-008 chegou ao Mailpit local; a senha não foi trocada.

- ENG-010 — Organizations & Business Units, concluída localmente.
- ENG-011 — RBAC & Tenant Context, não iniciada.

## Registro anterior

A sequência da Software Architecture Bible permanece: fundação, contratos, fatia vertical do pedido, preparo, analytics, Bloom e gates de tenant, concorrência, idempotência, acessibilidade e rollback. O incremento antigo chamado "Identity Integration (ENG-004)" foi substituído por esta missão de Design System; a integração de identidade foi a ENG-008. O perfil de negócio foi a ENG-009. Organização e unidade passam a ser a ENG-010.
