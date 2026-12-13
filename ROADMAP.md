# BRASEA — Roadmap de engenharia

A ENG-020 consolida ENG-017 a ENG-019 com a landing WEB-001 e o acesso WEB-002 na branch candidata. A ENG-021 é a próxima missão prevista para pedidos.

Atualizado em 11/12/2026, com a ENG-019 concluída localmente. Catálogo (produtos e categorias), ingredientes, estoque por unidade, fichas técnicas, custos e cardápio por unidade são as gestões operacionais reais; pedidos ainda não existem. A concepção homologada não é reaberta. Não há datas confirmadas.

## Frentes

| # | Frente | Estado real |
|---|---|---|
| 1 | Engineering & Visual Foundation | ENG-001 concluída com limitações. ENG-002 entregou a fundação frontend e a autenticação somente interface. ENG-004 consolida o Design System. ENG-005 entrega a casca navegável da pré-visualização. ENG-006 entrega a fundação local de infraestrutura e o identity-service técnico. ENG-007 entrega a fundação do gateway e a fronteira técnica do BFF. ENG-008 entrega a primeira autenticação OIDC local. ENG-009 entrega o perfil de negócio persistido. |
| 2 | Identity & Workspace | O realm `brasea`, o cliente confidencial e a sessão do BFF existem no ambiente local. O identity-service valida o access token da audiência `brasea-identity`, persiste o perfil, a organização, a unidade e o vínculo. A ENG-011 acrescenta os papéis OWNER, MANAGER, CASHIER e KITCHEN, a matriz técnica `2026.11.30` e o escopo por unidade. A ENG-012 abre `/app/workspace` como central autenticada. A ENG-013 acrescenta a decisão interna de autorização consumida pelo Operations. A Visão geral em `/preview/workspace` continua com dados de exemplo, separada da sessão. |
| 3 | Management & Operational Core | ENG-013 entregou a fundação do operations-service. ENG-014 entregou o catálogo (produtos e categorias) com RLS real e o Management autenticado em `/app/management/products` e `/app/management/categories`. ENG-015 entregou ingredientes e categorias de ingrediente, com a fundação de medição exata, em `/app/management/ingredients` e `/app/management/ingredient-categories`. ENG-016 entregou o estoque por unidade com livro imutável de movimentações, em `/app/management/inventory` e `/app/management/inventory/movements`. ENG-017 entregou fichas técnicas com rascunho e versões imutáveis em `/app/management/recipes`. ENG-018 entregou o custo de ingredientes e fichas em `/app/management/costs` e `/app/management/costs/recipes`. ENG-019 entregou o cardápio por unidade em `/app/management/menu`. Pedidos (ENG-021) ainda não existem. A pré-visualização continua demonstrativa. |
| 4 | Connected Operations | Não iniciada. Sem reserva atômica, Outbox ou coordenação de preparo. |
| 5 | Analytics | Não iniciada. Os gráficos da Visão geral são estáticos. |
| 6 | Bloom AI Engineering | Não iniciada. DEC-064 pendente. O painel Bloom da pré-visualização não chama modelo nem ferramenta. |
| 7 | Commercial Experience | Landing The Connected Table implementada pela WEB-001. Domínio oficial, páginas legais, destino comercial e publicação pendentes. |
| 8 | Quality, Security & Launch | Verificações locais da fundação e do frontend. Sem deploy, sem CI executada nesta missão como publicação. |
| 9 | Portfolio Experience | Não iniciada. |

## Próximas missões

A ENG-010 a ENG-013 estão concluídas localmente. Convite, cobrança, transferência de propriedade e evento Kafka continuam fora. A mensagem de recuperação da ENG-008 chegou ao Mailpit local; a senha não foi trocada.

- ENG-012 — Intelligent Workspace, concluída localmente.
- ENG-013 — Operations Service Foundation, concluída localmente.
- ENG-014 — Products & Categories, concluída localmente.
- ENG-015 — Ingredient Management, concluída localmente.
- ENG-016 — Inventory Management, concluída localmente; E2E ao vivo não executado por decisão da proprietária (09/12/2026), que fará os testes.
- ENG-017 — Recipe Management, concluída localmente; E2E não executado por decisão da proprietária; P1–P9 aprovadas em 09/12/2026.
- ENG-018 — Recipe Cost, concluída localmente em PR empilhado na ENG-017; E2E ao vivo não executado.
- ENG-019 — Menu Management, concluída localmente, empilhada na ENG-018; P1–P10 aprovadas em 11/12/2026; E2E ao vivo não executado.

## Registro anterior

A sequência da Software Architecture Bible permanece: fundação, contratos, fatia vertical do pedido, preparo, analytics, Bloom e gates de tenant, concorrência, idempotência, acessibilidade e rollback. O incremento antigo chamado "Identity Integration (ENG-004)" foi substituído por esta missão de Design System; a integração de identidade foi a ENG-008. O perfil de negócio foi a ENG-009. Organização e unidade passam a ser a ENG-010.
