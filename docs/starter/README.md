# BRASEA — Food Service OS

Initial engineering foundation, not a runnable ERP yet. Java 25 is the target; the first domain smoke test also runs on Java 21. No external credentials required for that test.

## Run the first domain test

```sh
bash scripts/test-domain.sh
```

## Next implementation: vertical slice

1. Validate stable Spring Boot/Cloud/AI BOM compatibility and initialize independent Maven projects (Java 25). Build Operations first.
2. Implement PostgreSQL/Flyway, catalog, recipe versions, stock reservations and order confirmation in one transaction; tenant-aware authorization and RLS. Test concurrent reservations and rollback.
3. Implement Identity/Keycloak and Gateway/BFF before exposing protected endpoints.
4. Implement transactional outbox, Kafka, Production inbox and kitchen tickets.
5. Build React/Vite workspace and POS/Kitchen integrated with contracts. Then Analytics and Bloom.

Use docs/architecture/BIBLE.md, docs/design-system and AGENTS.md. Decisions DEC-052–063 approved; model strategy DEC-064 not yet homologated. Use a single configurable provider initially as a provisional implementation choice, without paid calls by default. Do not deploy or merge without owner approval. No real customer data.

The stock balance example is an immutable local domain value, not a database concurrency solution or per-order reservation tracker. Spring applications, SQL migrations, actual API contracts, frontend and deployment are not yet implemented.
