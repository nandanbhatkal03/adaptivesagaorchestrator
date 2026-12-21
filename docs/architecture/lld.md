# Low-level design (outline)

## Message contract (`common-contracts`, built in M3)

- `MessageEnvelope` fields (schema v2): `messageId`, `sagaId`, `stepId`, `stepName`, `correlationId`, `causationId`, `idempotencyKey`, `type`, `schemaVersion`, `occurredAt`, `payload`. `causationId` is the `messageId` of the command a reply answers; it is required for events and `null` for commands ([ADR-0008](../adr/0008-envelope-v2-causation-id.md)).
- `IdempotencyKey.of(sagaId, stepName, action)` gives `"<sagaId>:<STEP>:<EXECUTE|COMPENSATE>"`. It is deterministic, so every retry reuses the same key.
- `EnvelopeCodec` owns the JSON format and is strict:
  - Unknown `schemaVersion` → `UnsupportedSchemaVersionException`.
  - Unknown fields, missing fields, an unknown type, or a payload that breaks its own rules → `MalformedMessageException`. Consumers dead-letter such messages.
- Money is always `BigDecimal` with scale 2. JSON decimals never pass through a `double`.
- `MessageType` maps each wire type to exactly one record. `Command` and `Event` are sealed interfaces, and a test checks the mapping covers every case.

| Step | Command → participant | Success | Business rejection | Compensation |
|---|---|---|---|---|
| CREATE_ORDER | `CreateOrderCommand` → order | `OrderCreated` | `OrderRejected` | `CancelOrderCommand` → `OrderCancelled` |
| RESERVE_INVENTORY | `ReserveInventoryCommand` → inventory | `InventoryReserved` | `InventoryRejected` | `ReleaseInventoryCommand` → `InventoryReleased` |
| AUTHORIZE_PAYMENT | `AuthorizePaymentCommand` → payment | `PaymentAuthorized` | `PaymentDeclined` | `RefundPaymentCommand` → `PaymentRefunded` |
| APPROVE_ORDER | `ApproveOrderCommand` → order | `OrderApproved` | n/a | not compensable (final step) |

Any step can also reply with `OperationFailed(errorCode, detail, retryable)`. It reports facts only; the orchestrator classifies them.

## Participant package layout (hexagonal)

`domain` (pure Java) ← `application` (use cases + ports) ← adapters: `api`, `messaging`, `outbox`, `idempotency`, `persistence`. The `*ArchitectureTest` in each service enforces this.

## Participant message handling (M4)

`CommandListener` (manual ack) → `CommandProcessor` (`@Transactional`): inbox insert → idempotency lookup → `CommandHandler` → result recorded → reply written to `outbox_message`. The ack is sent only after commit.

| Situation | Result |
|---|---|
| Same `messageId` again | `DUPLICATE`: no business change, no reply |
| New `messageId`, known idempotency key | `REPLAYED`: the stored reply is re-sent |
| `Committed` / `Rejected` | Recorded in `idempotency_record`; reply sent |
| `Failed` (`OperationFailed`) | Not recorded, so a retry runs the handler again |
| Malformed message | Rejected without requeue → DLQ |
| Any other exception | Nack with requeue; the quorum queue's `x-delivery-limit` (5) then dead-letters it |

`OutboxRelay` claims rows with `FOR UPDATE SKIP LOCKED`, publishes with publisher confirms and mandatory returns, then sets `published_at`.

## Orchestrator (M4; P1/P2 parts in M5–M7)

Packages under `com.example.adaptivesaga.orchestrator`, enforced by `OrchestratorArchitectureTest`:

| Package | Contents |
|---|---|
| `domain` | `SagaInstance` (aggregate with step and compensation executions, pending commands, transitions, decisions), `OrderSagaDefinition` (CREATE_ORDER → RESERVE_INVENTORY → AUTHORIZE_PAYMENT → APPROVE_ORDER; the first three have compensations, APPROVE_ORDER has none) |
| `state` | `SagaStateMachine`: the only caller of `SagaInstance.changeStatus`; its tables are parity-tested against [state-machine.mmd](state-machine.mmd) |
| `recoverypolicy` | `RecoveryPolicy` port, `FixedRecoveryPolicy` (B0), `RetrySettings` (exponential backoff with seeded jitter, attempt and elapsed-time budget) |
| `compensation` | `CompensationPlanner`: SUCCEEDED steps in reverse order, one at a time |
| `application` | `OrderSagaEngine` (pure: start, reply, timeout, wake-up), `SagaService` (transactions, optimistic-lock retry), ports `SagaRepository`, `CommandPublisher`, `ReplyInbox`, `JitterSource`, `SagaHistory` |
| `persistence`, `inbox`, `outbox`, `messaging`, `scheduler`, `api` | JPA/JDBC adapters, reply listener, outbox relay, `SagaWakeupScheduler` (claims due Sagas by `next_wakeup_at` with SKIP LOCKED), REST controller |

REST: `POST /api/orders` → 202 with `Location: /api/sagas/{id}`; `GET /api/sagas/{id}` returns status, steps and the transition history. OpenAPI is served by springdoc at `/v3/api-docs` (see TD-12).

Still to come: `FailureClassifier` and the failure-aware policy (M5), `OutcomeVerifier` (M6), restart recovery beyond outbox replay (M7).
