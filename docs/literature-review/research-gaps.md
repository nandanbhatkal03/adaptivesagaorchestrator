# Research gaps and the project's contribution

Correction C1 is applied: the novelty claim is narrowed to an **implementation and measured comparison**.

## What this project does not claim as new

Sagas (Garcia-Molina & Salem, 1987), adaptive or dynamic orchestration (Chen 2026; Mishra 2024), the transactional outbox, idempotency keys, and fault injection are all prior art. Combining them is not a contribution either: Chen (2026) already does so.

## The contribution

1. An **explicit, testable failure-classification and recovery policy**, implemented as pure code with a version, and audited for every decision.
2. **Verification of ambiguous outcomes before any retry or compensation**, implemented and measured.
3. **Orchestrator restart recovery tested at named, controlled crash points.**
4. A **measured comparison against a strong baseline** (B0 also has idempotency, inbox/outbox and bounded retries; see ADR-0004). It judges business outcomes under identical faults.
5. A **reproducible fault matrix**, with configuration, seeds and raw data published.

The validity report found none of the 11 surveyed papers implementing and measuring item 2 across restarts (item 3). That does not show that no other work has done so; the literature search is still to be widened (blueprint §5.3).

## Gaps (from the validity report §5)

| Gap | Already covered by prior work | What remains for this project | How it is evaluated |
|---|---|---|---|
| G1 Failure classification | Chen identifies exception types and switches strategy using a score | An explicit, testable policy | Business outcomes for B0 vs P1/P2 under identical faults; decision accuracy only as a secondary check |
| G2 Ambiguous outcomes | Li & Li describe querying or retrying with the same ID; ASO-Saga retries with idempotency keys | Implement verification and measure it | T05: commit, then drop the response; count duplicate effects and wrongly compensated Sagas |
| G3 Redelivery and restart | Li & Li argue the restart case; Chen injects pod restarts | Restart the orchestrator at controlled points | T07/T08/T12 at named crash points; count unresolved Sagas |
| G4 Compensation failure | Li & Li describe retryable refund and release | Durable escalation (`COMPENSATION_FAILED` → `MANUAL_INTERVENTION_REQUIRED`) and fault tests | T09; check invariant 5 |
| G5 Overhead | ASO-Saga, Chen and Daraghmi measure their own designs | Measure the cost of this policy | Throughput, p95/p99, recovery time, CPU/memory |
| G6 Reproducibility | Speth and Daraghmi link public code | Publish the fault matrix, configuration and raw data | Scripts work from a clean checkout |

Li & Li (2026) is treated as **close prior work for G2–G4**, and Chen (2026) as **the closest system**.
