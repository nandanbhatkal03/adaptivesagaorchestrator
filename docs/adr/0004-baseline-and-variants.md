# ADR-0004: Baseline B0 and variants P1/P2

- Status: Accepted
- Date: 2026-12-17
- Applies correction C5 from the validity report.

## Context

If the evaluation only checks that the failure-aware policy picks the actions its own table expects, it shows only that the code works (validity report §6, item 5). A weak baseline, for example one without idempotency or retries, would inflate any improvement. The variants must differ only in the recovery behaviour under study.

## Decision

### Shared by all variants

- The same services, topology, `OrderSaga` definition, state machine and database schema.
- Idempotency keys, participant inbox/outbox, orchestrator inbox/outbox.
- The same retry budget: max attempts, max elapsed time, base and max delay, and seeded jitter.
- After a restart, the outbox relay publishes any unpublished outbox rows. This is part of the outbox pattern, not a P2 feature.
- `InvariantChecker` runs after every run of every variant. An invariant violation counts as a result, not as a crash of the run.

### Variant switches (configuration, recorded with every run)

| Setting | B0 | P1 | P2 |
|---|---|---|---|
| `saga.recovery.mode` | `FIXED` | `FAILURE_AWARE` | `FAILURE_AWARE` |
| `saga.recovery.verify-outcome.enabled` | `false` | `false` | `true` |
| `saga.restart-recovery.mode` | `OUTBOX_ONLY` | `OUTBOX_ONLY` | `FULL` |

### B0: fixed policy

B0 has no failure classifier, so it treats every failure the same way:

- **Any failure reply** (transient or permanent): retry with the same idempotency key until the shared budget runs out, then compensate the steps recorded as `SUCCEEDED`, in reverse order.
- **Timeout:** handled exactly like a failure reply. B0 compensates only steps it recorded as `SUCCEEDED`. It does not compensate the step that timed out, because it doesn't know whether that step committed.
- **Compensation failure:** retried within the budget, then `MANUAL_INTERVENTION_REQUIRED`. B0 must also never falsely mark a Saga as compensated.

### P1: failure-aware policy

The failure classifier (blueprint §8.6) chooses `RETRY`, `DEFER`, `COMPENSATE`, `ESCALATE` or `IGNORE_DUPLICATE`. With verification switched off, an unclear outcome is retried with the same key up to the budget and then escalated. It is never compensated blindly.

### P2: P1 plus verification and full restart recovery

An unclear outcome enters `VERIFYING_OUTCOME` and calls the participant's operation-status endpoint before any retry or compensation. On startup the orchestrator scans unfinished Sagas and verifies in-flight or unknown steps first.

### Metrics

Primary metrics, compared under identical faults:
- duplicate side effects
- unresolved Sagas
- wrongly compensated Sagas
- valid end-state rate

Secondary metrics:
- recovery time
- throughput and p95/p99 latency
- CPU and memory

Recovery decision accuracy against `testing/expected-action-matrix.csv` is reported **only as a secondary check**.

## Consequences

- G1–G3 are judged on business outcomes, which the policy table does not decide in advance.
- Because B0 already has idempotency, P1 and P2 may not reduce duplicate side effects. In that case the experiments report a null result honestly.
- The flags are needed from M4 onwards, even though only `FIXED` exists until M5.

## Sources

- Blueprint §14.1 and §14.3; validity report §5 and §6, item 5.
