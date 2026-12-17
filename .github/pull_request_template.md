## What and why

<!-- One paragraph. Link the milestone (M3–M8) and any ADR. -->

## Checklist

- [ ] **Invariants:** which of invariants 1–6 (blueprint §8.7) could this change affect? How is each still guaranteed?
- [ ] **Failure modes:** is every new failure mode covered by a test (at least one failure-path test)?
- [ ] **State machine:** do any transitions change? `state-machine.mmd` and ADR-0003 updated?
- [ ] **Migration:** is any schema change in a new Flyway migration (never edit an applied one)?
- [ ] **Contracts:** if the message format changed, was `schemaVersion` bumped and the golden samples updated?
- [ ] **Boundaries:** no cross-service table access and no framework imports in `domain` (ArchUnit green)?
- [ ] **Config and secrets:** new values externalised, and no secrets committed?
- [ ] **Docs:** ADR / HLD / LLD / tech-debt updated?
- [ ] **Experiments:** no result values added without raw data?
- [ ] `./mvnw clean verify` passes locally (paste the reactor summary below).

## Verification

<!-- Commands run and their outcome. Do not claim anything that was not run. -->
