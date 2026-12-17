# Software Requirements Specification (outline)

Base text: blueprint §9 (FR-01 to FR-15, the non-functional requirements) and §8.7 (invariants 1–6). This outline records the changes made to them and their traceability.

## Changes to the blueprint requirements

| Change | Source |
|---|---|
| A Saga reaches `FAILED_COMPENSATED` only when every required compensation is `COMPENSATED`. A step that is `COMPENSATION_FAILED` drives the Saga to `MANUAL_INTERVENTION_REQUIRED` (FR-11, invariant 5) | C4, ADR-0003 |
| The evaluation compares business outcomes (duplicate side effects, unresolved Sagas, wrongly compensated Sagas, valid end-state rate) between B0 and P1/P2. Decision accuracy is secondary | C5, ADR-0004 |
| Schema migrations use Flyway rather than Liquibase, to stay open source | ADR-0006 |
| All services run in UTC | database-design.md |

## Traceability (filled in per milestone)

| Requirement | Implemented in | Verified by |
|---|---|---|
| FR-04 local transaction per participant | Schema: M3; handlers: M4 | `*ServiceApplicationIT` (M3); T01 (M4) |
| FR-05 stable IDs and idempotency key | `MessageEnvelope`, `IdempotencyKey` (M3) | `ContractModelTest`, `EnvelopeCodecTest` |
| FR-12 duplicate detection | `inbox_message`, `idempotency_record` PKs (M3); handlers (M4/M6) | `*ServiceApplicationIT` (duplicate key rejected); T06 (M6) |
| FR-15 health | Actuator readiness/liveness (M3) | `*ServiceApplicationIT`, `scripts/run-tests.sh --smoke` |
| NFR Security: no internal details in errors | RFC 7807 problem details, stack traces off (M3) | `unknownPathsReturnProblemDetailsWithoutInternals` |
| NFR Portability | Pinned images, Podman Compose (M3) | `scripts/start-local.sh` from empty volumes |
| Invariant 4 (one effect per operation) | DB unique constraints (M3) | `databaseAllowsOnlyOne*PerOrder` |
| T10 no negative stock | `CHECK (available >= 0)` (M3) | `databaseRejectsStockGoingNegative` |
