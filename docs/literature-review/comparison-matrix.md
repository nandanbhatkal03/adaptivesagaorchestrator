# Comparative literature matrix

Based on blueprint §6.2, updated with the validity report's ratings and corrections C2 and C7. The "Reliability as evidence" column is the reviewer's judgement, not a formal quality score.

| Work | Main approach | Fit | Reliability as evidence | Use it for | Consideration for this project |
|---|---|---|---|---|---|
| Garcia-Molina & Salem (1987), ACM SIGMOD | Original Saga model: long-lived transactions as local transactions with compensations | Foundational | Peer-reviewed original | Definition of Saga and compensation | Cite for the definition; it says nothing about microservices or messaging |
| Li & Li (2026), IEEE | Five-layer review of correctness, deployment and cost | Very high | Reasoned review, no experiments | Invariants, guarantee boundaries, ambiguous outcomes | **Close prior work for G2–G4.** It describes querying or retrying with the same operation ID, restarts, and compensation failure, but implements and measures none of them |
| Chen (2026), IEEE | Saga + outbox + idempotent tokens + intent logs + dynamic compensation | Very high | Weak reporting | **Closest system;** compare feature by feature | Combining these mechanisms is not novel. **Do not use its numbers as a benchmark target (C7):** the P99 vs mean mismatch, the reused γ coefficient and the single-node setup make them unreliable |
| Mishra, ASO-Saga (2024), supporting | Parallel execution, batched compensation | High | Weak venue, narrow tests | Related work on compensation scheduling | "Adaptive" here means fixed parallelism rules, not failure classification. **Do not use its figures (C7):** its 5-step recovery is about 35% slower, and its choreography baseline has no retries. The journal is discontinued in Scopus; check with the guide |
| Daraghmi et al. (2022), supporting | Quota cache + commit sync for isolation | Medium-high | Some figures are inconsistent | The Saga isolation limitation | **Do not quote its throughput figures (C7);** its load settings and percentages are inconsistent |
| Koyya & Muthukumar (2022), IEEE | Survey of Saga frameworks | Medium-high | Based on documentation, no measurements | Separating coordination from business logic | Reflects the frameworks as of 2022 |
| Speth et al. (2022), IEEE | Spring Boot + Eventuate Tram reference architecture | Medium-high | Short architecture paper, no results | Reference design, tracing | Its "self-adaptation" is autoscaling, not failure recovery |
| Megargel et al. (2021), IEEE | Orchestration vs choreography decision framework | Medium | Illustrative scoring only | Why orchestration | Cite for the trade-offs, not as proof that orchestration is better |
| Nadeem & Malik (2022), IEEE/ACM | Workflow-engine orchestration (Temporal) | Medium | Short paper, single-user study | Debugging visibility | Preliminary evidence only |
| Babin et al. (2015), IEEE | Event-B refinement and proof of runtime compensation | Low-medium | Formal proofs on one case study | Invariant preservation | **(C2)** Its "compensation" means replacing a failed service with an equivalent one at runtime. That is **not** Saga-style semantic rollback. Cite it only for preserving invariants |
| Zhang et al., GRIT (2019), IEEE | OCC + deterministic databases | Low | Demo paper, no results | A contrasting, serialisable approach | Different architectural assumptions |
| Jamshidi et al. (2018), IEEE Software | Guest editors' introduction | Low | Editorial | Introduction background only | Not a study of transactions |
