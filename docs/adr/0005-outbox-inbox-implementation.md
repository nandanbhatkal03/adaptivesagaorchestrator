# ADR-0005: Outbox, inbox and idempotency implementation

- Status: Accepted
- Date: 2026-12-17

## Context

Every participant and the orchestrator need the same three things:
- an inbox for duplicate message IDs
- an idempotency record that stores each operation's result
- an outbox with a relay that publishes to the broker

The shared code would depend on Spring (transactions, AMQP) and JPA/JDBC. The build prompt (§4.4) allows a shared copy in `common-contracts` only if it stays free of Spring and JPA.

## Decision

1. **Each service keeps its own small copy** of the inbox, idempotency and outbox code and tables. The duplication is intentional: it keeps `common-contracts` free of frameworks and each service deployable on its own. The shared, framework-free parts live in `common-contracts`: the envelope, the idempotency key derivation and the codec.
2. **One local transaction per handled message:** insert into `inbox_message` (unique `message_id`), then insert into or read from `idempotency_record` (unique `idempotency_key`, stored result), then apply the business change, then insert into `outbox_message`. If the inbox row already exists, the message is a duplicate. If the idempotency row exists, the stored result is re-sent.
3. **Relay:** reads unpublished rows with `SELECT … FOR UPDATE SKIP LOCKED`, in bounded batches oldest-first. It publishes with publisher confirms and sets `published_at` only after the broker confirms. Relay failures leave the row unpublished for the next poll.
4. **Consumers** acknowledge manually, only after the local transaction commits. Messages that fail to parse go to the dead-letter queue (the classifier will label them `UNKNOWN` from M5).
5. **Schema:** created by each service's own Flyway migrations (ADR-0006), not by Hibernate.
6. No Redis, Eventuate Tram or Spring Modulith outbox: PostgreSQL unique constraints are enough (blueprint §10.4).

## Consequences

- About 3–4 similar classes per service. If they drift, the per-service ArchUnit and integration tests catch it.
- The tables exist from M3. Their handlers and relays arrive in M4, and hardening comes in M6.

## Sources

- Blueprint §5.3, §7.1, §11.2 and §11.4; build prompt §4.4 and §5.3.
