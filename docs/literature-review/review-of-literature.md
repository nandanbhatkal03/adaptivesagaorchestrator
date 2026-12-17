# Review of literature (outline)

An outline-depth draft. Each entry needs a full reading of the paper before the survey article is written. Corrections C1, C2 and C7 are applied; ratings follow the validity report.

## Foundations

**Garcia-Molina & Salem (1987).** They define a Saga as a long-lived transaction split into a sequence of local transactions, each paired with a compensating transaction that semantically undoes it. This project inherits that definition, including the point that compensation is a new operation, not a rollback.

## Closest prior work

**Li & Li (2026), five-layer review.** A five-page review with a logical case study of an order, inventory and payment flow. It covers idempotency keys, inbox/outbox, stable operation IDs, reconciliation, restarts and compensation failure. It has no implementation or benchmark, which the authors acknowledge. It is the closest *conceptual* prior work for G2–G4: this project implements and measures what it argues.

**Chen (2026), cloud-native e-commerce transactions.** The closest *system*: Saga orchestration, outbox, idempotent tokens, intent logs, consistency scoring and dynamic compensation. Its reporting is weak (a mean difference presented as a P99 figure, an underspecified score formula, a single-node setup while reporting node loss). This project compares against it feature by feature and does not use its numbers as targets.

**Mishra (2024), ASO-Saga.** Parallel step execution and batched compensation, on a Python/SQLite prototype running on one core. Its "adaptive" means fixed rules on parallelism and dispatch, not failure classification. Its recovery gain applies to an 8-service chain, and on the 5-step order Saga it is slower. Related work on compensation scheduling only. The journal is discontinued in Scopus (to confirm with the guide).

## Design and architecture

**Koyya & Muthukumar (2022).** A documentation-based survey of Saga frameworks. It motivates separating coordination from business logic.

**Speth et al. (2022).** A Spring Boot and Eventuate Tram reference architecture with tracing. Its self-adaptation is autoscaling. Used as a reference design.

**Megargel et al. (2021).** A weighted decision framework for orchestration versus choreography. Cited for the trade-offs (ADR-0001).

**Nadeem & Malik (2022).** Porting TrainTicket to a workflow engine. Preliminary, single-user evidence on debuggability.

## Correctness and isolation

**Babin et al. (2015).** Event-B refinement and proof of *runtime compensation* in web-service compositions. **Note (C2):** there, "compensation" means switching a failed service to a functionally equivalent one at runtime. It is not Saga-style semantic rollback of committed work. The paper is cited only to motivate stating and preserving invariants.

**Daraghmi et al. (2022).** A quota cache and commit-sync service to address Saga's lack of isolation. Cited for the isolation problem; its throughput figures are not quoted because they are inconsistent.

## Contrast and background

**Zhang et al. (2019), GRIT.** Serialisable cross-database transactions via OCC and deterministic databases. A contrasting approach.

**Jamshidi et al. (2018).** Background on microservices; names self-healing as an open challenge.
