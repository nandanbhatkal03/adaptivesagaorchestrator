# ADR-0003: Saga and step state model, including `COMPENSATION_FAILED`

- Status: Accepted
- Date: 2026-12-17
- Applies correction C4 from the validity report.

## Context

Blueprint §8.5 lists Saga and step states. Gap G4 relies on a `COMPENSATION_FAILED` state that neither list defines (validity report §6, item 4). Without a clear definition, a Saga whose refund keeps failing could be mistaken for one that was rolled back, which would break invariant 5.

## Decision

### Saga states

| State | Meaning | Terminal |
|---|---|---|
| `STARTED` | Saga persisted; no command sent yet | No |
| `RUNNING` | Forward steps are executing | No |
| `WAITING_FOR_RETRY` | A step is waiting for its `next_attempt_at` (retry or deferral) | No |
| `VERIFYING_OUTCOME` | A step's outcome is unknown; the participant's status endpoint is being checked | No |
| `COMPENSATING` | Forward execution stopped; compensations are running in reverse order | No |
| `COMPLETED` | Every required step `SUCCEEDED` (invariant 1) | Yes |
| `FAILED_COMPENSATED` | Forward execution failed and **every** required compensation is `COMPENSATED` (invariant 5) | Yes |
| `FAILED_UNRECOVERABLE` | The Saga failed and there is nothing to compensate (e.g. CreateOrder rejected), or the input cannot be acted on safely (e.g. a malformed start request) | Yes |
| `MANUAL_INTERVENTION_REQUIRED` | Automatic recovery stopped: a compensation is `COMPENSATION_FAILED`, verification was exhausted, or the failure is unclassified. A `manual_intervention` row and an alert metric exist | Yes, for metrics; resumable only through the audited admin API |

### Step states

| State | Meaning |
|---|---|
| `PENDING` | Not started |
| `COMMAND_PUBLISHED` | Command written to the orchestrator outbox in the same transaction as the decision |
| `IN_PROGRESS` | Broker confirmed the command's publication; the step's timeout clock runs from here |
| `SUCCEEDED` | Participant reported (or verification confirmed) a committed result |
| `RETRY_SCHEDULED` | Waiting for `next_attempt_at`; the retry reuses the same idempotency key |
| `UNKNOWN_OUTCOME` | Timed out or the response was lost; must not be retried or compensated blindly (invariant 6) |
| `FAILED` | Permanently rejected, or the policy gave up on it; no business effect to compensate |
| `COMPENSATION_PENDING` | Step had succeeded; its compensation is enqueued or being retried |
| `COMPENSATED` | Compensation confirmed |
| `COMPENSATION_FAILED` | **New (C4).** The compensation used up its retries or was permanently rejected. This is a step-level state. It always drives the Saga to `MANUAL_INTERVENTION_REQUIRED`, never to `FAILED_COMPENSATED` |

### Rules

1. `SagaStateMachine` is the only component that changes these states. Any transition not in [state-machine.mmd](../architecture/state-machine.mmd) is rejected and logged, never applied. This also covers late or replayed events (T11).
2. A Saga is `COMPLETED` only if every required step is `SUCCEEDED`.
3. A Saga is `FAILED_COMPENSATED` only if every step that had `SUCCEEDED` is now `COMPENSATED`.
4. While any step is `UNKNOWN_OUTCOME`, the only allowed actions on it are verify or escalate.
5. Leaving `MANUAL_INTERVENTION_REQUIRED` needs an authenticated, audited and idempotent admin action (M6).

## Consequences

- `compensation_execution` records each compensation attempt. The step's state summarises the latest result.
- The metrics report manual-intervention Sagas apart from failed-compensated ones (blueprint §14.3, "Unresolved Saga count").
- The LLD and the state-machine tests (M4) must cover every row above. M6 adds the T09 tests for `COMPENSATION_FAILED`.

## Sources

- Blueprint §8.5 and §8.7; validity report §6, item 4.
