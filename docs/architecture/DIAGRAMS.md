# Diagramas lógicos — rascunhos C4

## Contexto
```mermaid
flowchart LR
 U[Colaboradores] --> B[BRASEA]
 B --> AI[Provedor de IA]
 B --> BK[Backup externo]
```
## Containers
```mermaid
flowchart TD
 W[React Web] --> N[Nginx]
 N --> G[Gateway BFF]
 N --> K[Keycloak]
 G --> I[Identity]
 G --> O[Operations]
 G --> P[Production]
 G --> A[Analytics]
 G --> B[Bloom]
 O --> Q[Kafka]
 P <--> Q
 Q --> A
 A --> Q
 Q --> B
 B --> M[AI Provider]
 I --> DI[(Identity DB)]
 O --> DO[(Operations DB)]
 P --> DP[(Production DB)]
 A --> DA[(Analytics DB)]
 B --> DB[(Bloom DB)]
 K --> DK[(Keycloak DB)]
```
## Componentes Operations
```mermaid
flowchart TD
 R[REST adapter] --> U[ConfirmOrder use case]
 U --> O[Order domain]
 U --> I[Inventory public port]
 U --> C[Catalog and Recipe ports]
 U --> T[Transaction: order + reservation + outbox]
 T --> D[(PostgreSQL)]
 D --> P[Outbox publisher]
 P --> K[Kafka]
```
Diagramas preliminares, não topologia executada.
