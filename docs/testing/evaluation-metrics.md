# Evaluation metrics

Definitions follow blueprint §14.3. Correction C5 is applied: **business outcomes are the primary comparison** between B0, P1 and P2 under identical workloads and faults (ADR-0004). Every metric states its denominator.

## Primary (correctness and business outcome)

| Metric | Definition | Denominator |
|---|---|---|
| Duplicate side-effect count | Business effects beyond the first for the same participant operation key (reservations, payments, refunds) | Count, per run |
| Unresolved Saga count | Sagas not in an end state after the observation window. `MANUAL_INTERVENTION_REQUIRED` is reported separately | Count, per run |
| Wrongly compensated Sagas | Sagas that compensated a step whose operation had actually committed and should have been kept, or that left a committed effect uncompensated on failure | Started Sagas with an injected fault |
| Valid end-state rate | Sagas in an allowed end state with **no** invariant violation (`InvariantChecker`) | Started Sagas |
| Transaction completion rate | Sagas that reached `COMPLETED` within the window | Started Sagas |
| Compensation success rate | Required compensations that reached `COMPENSATED` | Required compensations |

## Secondary (cost)

| Metric | Definition |
|---|---|
| Recovery time | From injected-failure detection to successful recovery, **reported separately** from time to escalation |
| Throughput | Completed business transactions per second under a stated workload |
| p95/p99 latency | End-to-end transaction latency. Whether retries and failures are included is stated per table |
| CPU and memory | Per service, sampled during the run |
| Recovery decision accuracy | Correct actions ÷ classified fault cases, against `testing/expected-action-matrix.csv` (M5). **A sanity check only, not evidence for RQ1** |

All result tables stay **To be measured** until real runs produce raw data under `docs/experiments/raw-results/`.
