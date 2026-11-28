# Contratos candidatos

Base REST: /api/v1/{service}. Gateway/BFF: login por redirecionamento OIDC, logout protegido e sessão.

| Serviço | Operações iniciais |
|---|---|
| Identity | GET /organizations; GET /organizations/{id}/units; POST /memberships |
| Operations | GET/POST /products; POST /recipes/{id}/versions; GET /inventory/balances; POST /inventory/movements; POST /orders; PUT /orders/{id}/items; POST /orders/{id}/confirm; POST /orders/{id}/cancel; POST /orders/{id}/deliver |
| Production | GET /tickets; POST /tickets/{id}/start; POST /tickets/{id}/complete; GET /stream |
| Analytics | GET /dashboard; GET /sales; GET /inventory |
| Bloom | POST /conversations; POST /conversations/{id}/messages; GET /conversations/{id}/stream; POST /recommendations/{id}/approve |

Confirmação: expectedVersion + Idempotency-Key; retorna pedido confirmado, reserva e sincronização pendente. Erros em application/problem+json.

Eventos: OrderConfirmed, OrderCancelled, OrderDelivered, StockReserved, StockConsumed, StockReservationReleased, ProductionStartAuthorized, ProductionTicketCreated, ProductionStarted, ProductionCompleted, MembershipRevoked, InventoryRiskDetected, RecommendationPrepared, RecommendationApproved. Envelope: eventId, eventType, eventVersion, occurredAt, producer, organizationId, unitId quando aplicável, aggregateId, aggregateVersion, correlationId, causationId, payload.

Tópicos candidatos: brasea.identity.access.v1, brasea.operations.orders.v1, brasea.operations.inventory.v1, brasea.production.tickets.v1, brasea.analytics.signals.v1, brasea.bloom.recommendations.v1. Definir comando e recusa de autorização de preparo antes da implementação. Especificações não são OpenAPI/AsyncAPI executáveis; completar schemas, ACLs, status, exemplos e testes antes de codificar.
