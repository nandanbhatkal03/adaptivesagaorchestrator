# ADR-0008: Envelope schema v2 adds `causationId`

- Status: Accepted (decided by the project owner, 2026-12-21)
- Date: 2026-12-21
- Resolves tech debt TD-14

## Context

Every attempt of a Saga step shares one idempotency key (ADR-0002), and schema v1 replies carried no reference to the command they answered. The orchestrator therefore could not tell which attempt a reply belonged to. After a timeout, a late failure from attempt 1 was counted against attempt 2. On the last attempt this could start compensation while that attempt still succeeded, leaving its effect (for example an authorised payment) in place. That would add an artificial error to every variant and distort the B0/P1/P2 comparison.

## Decision

- `MessageEnvelope` gains `causationId`: the `messageId` of the message this one answers.
  - Required for events. `MessageEnvelope.replyWith` sets it to the command's `messageId`, so every participant reply, including a replayed stored result, names the exact attempt it answers.
  - `null` for commands in v2. Commands are only created by the orchestrator, and nothing reads a command's cause yet.
- The JSON field is always present (`null` allowed only where the model allows it). The codec stays strict: a missing field is malformed.
- `CURRENT_SCHEMA_VERSION` becomes **2**. A v1 message is rejected with `UnsupportedSchemaVersionException` and dead-lettered.
- The orchestrator applies this rule for steps and compensations alike:
  - A **failure or rejection** counts only if its `causationId` is the step's latest command. Otherwise the reply is recorded in `orchestrator_inbox` as `STALE` and changes nothing; the outstanding attempt keeps its timeout and budget.
  - A **success** is applied whichever attempt it answers. All attempts share one idempotency key, so the operation committed exactly once.

## Consequences

- One contract change for all services, released together; there are no deployed v1 consumers.
- Databases created before this change may still hold v1 envelopes in `idempotency_record` and unpublished outbox rows, which v2 code cannot read. Reset the local stack once with `scripts/stop-local.sh --purge`. Testcontainers databases are created fresh on every run.
- The orchestrator stores only each step's latest `commandMessageId`. A reply naming any other ID is treated as superseded, which is correct for failures and harmless for successes.

## Sources

- TD-14 (`docs/tech-debt.md`); ADR-0002, ADR-0005 and ADR-0007 §4–§5; blueprint §9 (late and out-of-order events, T11).
