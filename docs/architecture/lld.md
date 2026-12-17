# Low-level design (outline)

## Message contract (`common-contracts`, built in M3)

- `MessageEnvelope` fields: `messageId`, `sagaId`, `stepId`, `stepName`, `correlationId`, `idempotencyKey`, `type`, `schemaVersion`, `occurredAt`, `payload`.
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

## Orchestrator (M4–M7, to be detailed)

The ports follow build prompt §4.3: `FailureClassifier`, `RecoveryPolicy` (`FIXED` | `FAILURE_AWARE`), `SagaRepository` (optimistic locking), `CommandPublisher` (outbox only), `OutcomeVerifier`, `Clock`, `JitterSource`. `SagaStateMachine` owns every transition in [state-machine.mmd](state-machine.mmd).
