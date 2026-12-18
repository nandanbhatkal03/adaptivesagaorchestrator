# ADR-0007: Orchestrator and participant design for M4 (B0 baseline)

- Status: Accepted
- Date: 2026-12-18

## Context

M4 builds the first runnable Saga: the orchestrator with persisted state, the `FIXED` policy (B0), the participant handlers and the gateway. Several choices are not fixed by the blueprint or by ADR-0003 to ADR-0005. They are recorded here so that P1/P2 (M5–M7) build on the same mechanics.

## Decision

### 1. Persistence: JPA for aggregates, JDBC for message tables

- Aggregates use Spring Data JPA and Hibernate (blueprint §10.1): `saga_instance` with its steps and compensations, `customer_order`, `product_stock`/`stock_reservation` and `payment`. JPA entities live only in each service's `persistence` package and are mapped to plain domain objects (build prompt §4.3).
- `saga_instance.version` is a JPA `@Version`. Every change to a Saga also changes `updated_at`, so the version increases even when only a step changed. On a conflict, the application service reloads and retries (at most 3 times), then lets the message be redelivered.
- The inbox, idempotency and outbox tables, plus the append-only audit tables (`saga_transition`, `recovery_decision`, `manual_intervention`), use `JdbcClient`. They need `ON CONFLICT DO NOTHING` and `FOR UPDATE SKIP LOCKED`, which JPA does not express cleanly. `spring-jdbc` is already part of the JPA starter, so no dependency is added.

### 2. One table added beyond blueprint §11.4: `saga_transition`

The M4 gate asks that the "sequence of states [is] visible via API". `saga_transition` is an append-only log with one row per Saga-level or step-level transition, written by `SagaStateMachine` in the same transaction as the state change. `GET /api/sagas/{id}` returns it in order.

### 3. A single wake-up column for the scheduler

The aggregate computes `saga_instance.next_wakeup_at` as the earliest of: a step's `next_attempt_at`, a step's timeout deadline, or a compensation's retry or timeout deadline. The scheduler claims due Sagas one at a time with `SELECT … FOR UPDATE SKIP LOCKED LIMIT 1`, and processes each one in the same transaction as the claim. A partial index covers `next_wakeup_at`. A Saga whose wake-up fails is logged and skipped for the rest of that pass, so it cannot block the others. This is safe when several orchestrator instances run.

### 4. When a step is `IN_PROGRESS`

- A step enters `COMMAND_PUBLISHED` in the transaction that writes its command to the outbox.
- After the broker confirms the publish, the outbox relay calls `onCommandPublished(sagaId, messageId)` in a separate transaction. That call moves the step to `IN_PROGRESS` only if `messageId` is still the step's latest command, and starts its timeout clock.
- A reply can arrive before that callback runs. The state machine then applies `COMMAND_PUBLISHED → IN_PROGRESS` first: a reply proves the command was delivered.
- Known gap: the callback can be lost if the orchestrator crashes, or its database call fails, after the confirm. The step would then stay `COMMAND_PUBLISHED` without a timeout. Restart recovery (M7) closes this gap (TD-11).

### 5. How B0 maps onto the state model

B0 has no classifier (ADR-0004):
- Every failure is handled the same way: a business rejection, an `OperationFailed` reply, or a step timeout.
- A step with budget left goes `IN_PROGRESS → RETRY_SCHEDULED`, and the Saga goes `RUNNING → WAITING_FOR_RETRY`.
- When the budget is used up, the step goes to `FAILED` and the Saga starts compensation. If no step had succeeded, the Saga goes to `FAILED_UNRECOVERABLE` instead.
- B0 never uses `UNKNOWN_OUTCOME` or `VERIFYING_OUTCOME`.
- A failed compensation is retried within the same budget. After that, the step is `COMPENSATION_FAILED` and the Saga is `MANUAL_INTERVENTION_REQUIRED`, with a `manual_intervention` row.
- Compensations run one at a time, in reverse step order, and only for steps recorded as `SUCCEEDED`.

### 6. Retry budget (shared by every variant, ADR-0004)

`delay(n) = min(maxDelay, baseDelay · 2^(n-1)) + jitter · maxJitter` for the n-th retry. `jitter` is drawn from a seeded `JitterSource` in [0, 1). A retry is allowed only while `attempts < maxAttempts` and `now + delay − firstAttemptAt ≤ maxElapsed`.
- All values, and `policy-version`, live in `saga.recovery.*` in `application.yml`.
- Every `recovery_decision` row stores the policy version and the inputs used.
- The policy receives the jitter value and the current time as arguments, so it stays a pure function.

### 7. Participant failure semantics

| Situation | Reply | Recorded in `idempotency_record` |
|---|---|---|
| Business change committed | success event | `COMMITTED` |
| Business rule rejects (insufficient stock, payment over the simulated limit, order already exists) | rejection event | `REJECTED` |
| Compensation finds nothing to undo (no order, reservation or payment) | `OperationFailed(retryable=false)` | no. The orchestrator escalates, because B0 compensates only steps it recorded as `SUCCEEDED`, so this signals an inconsistency |
| Simulated transient fault (`fault` profile only) | `OperationFailed(retryable=true)` | no, so a retry runs the operation again |
| Unexpected exception (e.g. database down) | none. The transaction rolls back and the message is requeued; the quorum queue's `x-delivery-limit` (5) then dead-letters it | no |

- Same `messageId` again: acknowledged and skipped, because the first reply is already in the outbox.
- Same idempotency key with a new `messageId` (a retry): the recorded result is re-sent in a new envelope.

### 8. Deterministic faults for T02/T04 (until the full M6 fault hooks)

- T04, inventory: an order for more stock than is available is rejected (`INSUFFICIENT_STOCK`).
- T04, payment: an amount above `payment.simulation.decline-above` is declined (`LIMIT_EXCEEDED`).
- T02: only when the `fault` profile is active, payment answers `OperationFailed(retryable=true)` for the first `fault.payment.transient-failures` attempts of each operation whose `customerId` starts with `fault.payment.transient-customer-prefix`. The counter is in memory and per idempotency key.

### 9. Topology ownership

Services never declare queues or exchanges. `infrastructure/rabbitmq/definitions.json` is the only definition. Integration tests load that same file into the RabbitMQ Testcontainer with `rabbitmqctl import_definitions`.

### 10. Variant flags in M4

- `saga.recovery.mode=FAILURE_AWARE`, `saga.recovery.verify-outcome.enabled=true` and `saga.restart-recovery.mode=FULL` stop startup with a clear message until M5, M6 and M7 implement them.
- Each `saga_instance` records the `recovery_mode` it ran under.

### 11. End-to-end tests run the real jars

`testing/integration` is a Maven module that starts PostgreSQL and RabbitMQ with Testcontainers, initialised by the same `init-databases.sh` and `definitions.json` as the local stack. It then launches the five packaged jars as separate processes and drives them only through the gateway.
- It does not depend on any service module, so the enforcer ban on `*-service` dependencies still holds.
- It runs last in the reactor.

## Consequences

- The orchestrator's engine, state machine and B0 policy are pure Java and are unit-tested without Spring. ArchUnit checks that only the `state` package changes a status.
- The JDBC message-table code is duplicated in each service, as ADR-0005 accepts.
- M5 adds the classifier and `FAILURE_AWARE` behind the same `RecoveryPolicy` port. M6 adds verification. Neither changes the tables above, except for any columns M6 needs for verification.

## Sources

- Blueprint §8.5, §8.6, §11.3 and §11.4; build prompt §5.3, §5.4 and §8 (M4); ADR-0003, ADR-0004 and ADR-0005.
