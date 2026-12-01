# BRASEA — Roadmap de engenharia

Atualizado em 30/11/2026, com a ENG-012 concluída localmente. O Intelligent Workspace é a entrada autenticada. A concepção homologada não é reaberta. Não há datas confirmadas. Demonstrações de interface, a fundação dos serviços, a autenticação local, o perfil, a organização, o RBAC contextual e o workspace não contam como operação de negócio concluída.

## Frentes

| # | Frente | Estado real |
|---|---|---|
| 1 | Engineering & Visual Foundation | ENG-001 concluída com limitações. ENG-002 entregou a fundação frontend e a autenticação somente interface. ENG-004 consolida o Design System. ENG-005 entrega a casca navegável da pré-visualização. ENG-006 entrega a fundação local de infraestrutura e o identity-service técnico. ENG-007 entrega a fundação do gateway e a fronteira técnica do BFF. ENG-008 entrega a primeira autenticação OIDC local. ENG-009 entrega o perfil de negócio persistido. |
| 2 | Identity & Workspace | O realm `brasea`, o cliente confidencial e a sessão do BFF existem no ambiente local. O identity-service valida o access token da audiência `brasea-identity`, persiste o perfil, a organização, a unidade e o vínculo. A ENG-011 acrescenta os papéis OWNER, MANAGER, CASHIER e KITCHEN, a matriz técnica `2026.11.30` e o escopo por unidade. A ENG-012 abre `/app/workspace` como central autenticada, sem implementar POS, Kitchen, Bloom ou Operations. A Visão geral em `/preview/workspace` continua com dados de exemplo, separada da sessão. |
| 3 | Management & Operational Core | Não iniciada. As rotas de gestão da pré-visualização não implementam produtos, estoque, receitas ou pedidos. |
| 4 | Connected Operations | Não iniciada. Sem reserva atômica, Outbox ou coordenação de preparo. |
| 5 | Analytics | Não iniciada. Os gráficos da Visão geral são estáticos. |
| 6 | Bloom AI Engineering | Não iniciada. DEC-064 pendente. O painel Bloom da pré-visualização não chama modelo nem ferramenta. |
| 7 | Commercial Experience | Não iniciada. Sem landing. |
| 8 | Quality, Security & Launch | Verificações locais da fundação e do frontend. Sem deploy, sem CI executada nesta missão como publicação. |
| 9 | Portfolio Experience | Não iniciada. |

## Próximas missões

A ENG-010 e a ENG-011 estão concluídas localmente. A ENG-012 está concluída localmente. Convite, cobrança, transferência de propriedade e evento Kafka continuam fora. A mensagem de recuperação da ENG-008 chegou ao Mailpit local; a senha não foi trocada.

- ENG-011 — RBAC & Tenant Context, concluída localmente.
- ENG-012 — Intelligent Workspace, concluída localmente.
- ENG-013 — Operations Service Foundation, não iniciada.

## Registro anterior

A sequência da Software Architecture Bible permanece: fundação, contratos, fatia vertical do pedido, preparo, analytics, Bloom e gates de tenant, concorrência, idempotência, acessibilidade e rollback. O incremento antigo chamado "Identity Integration (ENG-004)" foi substituído por esta missão de Design System; a integração de identidade foi a ENG-008. O perfil de negócio foi a ENG-009. Organização e unidade passam a ser a ENG-010.
