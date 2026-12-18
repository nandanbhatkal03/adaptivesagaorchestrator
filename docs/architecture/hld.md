# High-level design (outline)

The full architecture is in blueprint §11. This file records what is built and the decisions taken so far.

## Components

```mermaid
flowchart TB
    Client --> Gateway[api-gateway, M4]
    Gateway --> Orch[saga-orchestrator, M4]
    Orch <--> ODB[(orchestrator_db)]
    Orch -- commands: saga.commands --> MQ[RabbitMQ 4.4]
    MQ -- replies: saga.events --> Orch
    MQ <--> Order[order-service]
    MQ <--> Inv[inventory-service]
    MQ <--> Pay[payment-service]
    Order <--> OD[(order_db)]
    Inv <--> ID[(inventory_db)]
    Pay <--> PD[(payment_db)]
    Orch -. "GET /internal/operations/{key}, M6" .-> Order & Inv & Pay
```

## Principles

| Principle | Where it is decided |
|---|---|
| Orchestration, not choreography | ADR-0001 |
| At-least-once delivery + idempotent processing + durable state | ADR-0002 |
| Saga/step state model incl. `COMPENSATION_FAILED` | ADR-0003, [state-machine.mmd](state-machine.mmd) |
| B0/P1/P2 differ only in policy switches | ADR-0004 |
| Per-service inbox/idempotency/outbox | ADR-0005 |
| Pinned versions; Flyway instead of Liquibase | ADR-0006 |
| One database and role per service | [database-design.md](database-design.md) |
| Services share only `common-contracts` | Maven enforcer + ArchUnit |

## Status (M4)

Built:
- M3: `common-contracts`; PostgreSQL and RabbitMQ topology; the three participant schemas.
- M4: participant command handlers (inbox + idempotency + outbox in one transaction, relay with publisher confirms); `saga-orchestrator` with the B0 fixed recovery policy, durable state, audit trail and wake-up scheduler; `api-gateway` (Spring Cloud Gateway WebMVC); an end-to-end test module that runs the real jars. Design decisions: [ADR-0007](../adr/0007-m4-orchestrator-design.md).

Next (M5): the failure classifier and the failure-aware policy (P1).
