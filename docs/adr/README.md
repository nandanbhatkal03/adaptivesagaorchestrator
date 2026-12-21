# Architecture Decision Records

Short records of decisions that shape the code. Each ADR states the context, the decision and its consequences. A superseded ADR is kept and marked as such.

| ADR | Title | Status |
|---|---|---|
| [0001](0001-orchestration-over-choreography.md) | Orchestration over choreography | Accepted |
| [0002](0002-at-least-once-with-idempotency.md) | At-least-once delivery with idempotent processing, not exactly-once | Accepted |
| [0003](0003-saga-and-step-state-model.md) | Saga and step state model, including `COMPENSATION_FAILED` | Accepted |
| [0004](0004-baseline-and-variants.md) | Baseline B0 and variants P1/P2 | Accepted |
| [0005](0005-outbox-inbox-implementation.md) | Outbox, inbox and idempotency implementation | Accepted |
| [0006](0006-version-pinning.md) | Version pinning and toolchain | Accepted |
| [0007](0007-m4-orchestrator-design.md) | Orchestrator and participant design for M4 (B0 baseline) | Accepted |
| [0008](0008-envelope-v2-causation-id.md) | Envelope schema v2 adds `causationId` | Accepted |

Template: context → decision → consequences → sources.
