# ADR-0002: At-least-once delivery with idempotent processing, not exactly-once

- Status: Accepted
- Date: 2026-12-17

## Context

RabbitMQ with publisher confirms and manual acknowledgements gives at-least-once delivery. A consumer can crash after committing its transaction and before acknowledging, so the same message can arrive again. An orchestrator can also time out on a step that the participant actually committed. Exactly-once delivery across a broker and several databases would need distributed transactions, which this project rules out.

## Decision

The system guarantees **at-least-once delivery + idempotent processing + durable state**:

1. Every message has a unique `messageId`. Consumers record it in an inbox table with a unique constraint, in the same local transaction as their business change.
2. Every business operation has an `idempotencyKey`, derived deterministically from `sagaId + stepName + action` and reused unchanged on every retry. Compensations use `action = COMPENSATE` and so have their own key.
3. Participants store each operation's result against its key. A repeated key re-sends the stored result and causes no second business effect.
4. Outgoing messages are written to an outbox in the same transaction, then published by a relay that waits for broker confirms.

The project claims neither exactly-once delivery nor global ACID. A compensation is a new business operation, not a rollback.

## Consequences

- Duplicate side effects become a measurable quantity (RQ2) with a target of zero for the tested operations.
- Every handler must be written to be idempotent, and tests must redeliver messages (T06).
- The outbox adds latency between commit and publish. The M8 measurements report that cost (RQ3).

## Sources

- Blueprint §7.1 (last paragraph), §11.2 and §15.2.
- Li & Li (2026) for the guarantee boundaries (validity report §4.1).
