# adaptivesagaorchestrator

**Failure-Aware Adaptive Saga Orchestration for Reliable Distributed Transactions in Event-Driven Microservices**: a research prototype in Java 25, Spring Boot 4.1, RabbitMQ 4.4 and PostgreSQL 18.

> **Status: milestone M3 (foundation).** Contracts, infrastructure, and the Order, Inventory and Payment services exist, with their own databases, schemas and health endpoints. No Saga runs yet: the orchestrator and the fixed-policy baseline arrive in M4.

## What this project is, and what it claims

An e-commerce order Saga (CreateOrder → ReserveInventory → AuthorizePayment → Complete, with payment simulated) is coordinated by a custom orchestrator. It persists Saga state, classifies failures and chooses a recovery action: retry, defer, verify the outcome, compensate, or escalate.

- **Guarantee:** at-least-once delivery + idempotent processing + durable state ([ADR-0002](docs/adr/0002-at-least-once-with-idempotency.md)). Not exactly-once, and not global ACID. A compensation is a new business operation, not a rollback.
- **Contribution (narrowed, see [research-gaps](docs/literature-review/research-gaps.md)):**
  - an explicit, testable failure-classification and recovery policy
  - **verification of ambiguous outcomes before retrying or compensating**
  - **orchestrator restart recovery tested at controlled points**
  - a measured comparison against a **strong baseline** ([ADR-0004](docs/adr/0004-baseline-and-variants.md))
  - a reproducible fault matrix

  Sagas (Garcia-Molina & Salem, 1987), the outbox, idempotency and adaptive orchestration are prior art. Li & Li (2026) is close prior work for G2–G4, and Chen (2026) is the closest system.
- **Results:** none yet. Every result table stays *To be measured* until real runs produce raw data.

## Repository layout

| Path | Contents |
|---|---|
| `common-contracts/` | Versioned message envelope, commands and events, idempotency key, strict JSON codec. No Spring |
| `order-service/`, `inventory-service/`, `payment-service/` | Participant services (hexagonal packages; Flyway schemas) |
| `infrastructure/` | Podman Compose file, PostgreSQL init, RabbitMQ topology |
| `scripts/` | Build, start/stop and test scripts (bash; on Windows use Git Bash) |
| `docs/adr/` | Architecture decisions 0001–0006 |
| `docs/architecture/` | HLD, LLD, state machine, database design |
| `docs/literature-review/` | References, comparison matrix and gaps, with the validity-report corrections applied |
| `docs/source/` | Blueprint and literature validity report (inputs) |

## Prerequisites

The versions below are the ones used and verified in development ([ADR-0006](docs/adr/0006-version-pinning.md)).

- JDK 25 (Eclipse Temurin 25.0.5.1+2; the enforcer requires 25.x). You don't need Maven: the wrapper downloads Maven 3.9.16 and checks its SHA-256.
- A Docker-API-compatible container runtime for local infrastructure and Testcontainers: Podman 5.8.10 (on Windows, a rootful `podman machine` on WSL2) with `docker-compose` v5.8.1 as the `podman compose` provider.
- bash (Git Bash on Windows) for `scripts/`.
- On Linux/macOS: `unzip`. Without it, the POSIX `./mvnw` downloads Maven's `.tar.gz` instead of the `.zip`, and the pinned SHA-256 (of the zip) correctly rejects it.

## Setup and commands

Each of these was run successfully on 2026-12-17 (Windows 11, Git Bash and PowerShell):

```bash
# 1. Local secrets (git-ignored). Replace every value.
cp infrastructure/containers/.env.example infrastructure/containers/.env

# 2. Build and run all tests: unit, ArchUnit, contract, Testcontainers integration,
#    Spotless check, enforcer rules, coverage gate. On Windows PowerShell: .\mvnw.cmd clean verify
scripts/build-all.sh

# 3. Start PostgreSQL and RabbitMQ, wait for health, apply the RabbitMQ topology
scripts/start-local.sh

# 4. Start each service as a real process against the local infrastructure and check readiness
scripts/run-tests.sh --smoke

# 5. Stop (add --purge to delete the data volumes)
scripts/stop-local.sh
```

The POSIX `./mvnw -B test` was also verified on Linux (Temurin 25 on Ubuntu 24.04, with `unzip`) on 2026-12-18. The `Jenkinsfile` passes the Jenkins declarative linter but has not been run on an agent ([tech debt TD-4](docs/tech-debt.md)).

Default local ports, all bound to 127.0.0.1:
- PostgreSQL 5432
- RabbitMQ 5672 and 15672 (management)
- order-service 8081, inventory-service 8082, payment-service 8083

Each service exposes `/actuator/health/{liveness,readiness}`.

## Configuration

All service settings come from environment variables: `SERVER_PORT`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_POOL_SIZE`. No secret has a default value, and secrets live only in the git-ignored `.env`. Services run in UTC.

## README checklist (blueprint §18)

- [x] Overview and abstract (above; full text in the blueprint)
- [ ] Problem statement and objectives (`docs/proposal/`, to do)
- [x] Architecture and Saga state diagrams (`docs/architecture/`)
- [x] Prerequisites and licence information
- [x] Local setup instructions (verified commands only)
- [x] Environment variable example file without secrets
- [x] Build and test commands
- [ ] API documentation and sample requests (M4: springdoc + Bruno)
- [ ] Failure scenarios and how to run them (M6–M7)
- [ ] Experiment protocol and metric definitions (metrics: [evaluation-metrics](docs/testing/evaluation-metrics.md); protocol in M8)
- [ ] Results with configuration and raw data (M8)
- [x] Known limitations ([tech-debt](docs/tech-debt.md)) and future work
- [x] Research citations ([references](docs/literature-review/references.md))

## Licence

Apache-2.0 (see `LICENSE`). Every dependency is open source. Liquibase 5.x (FSL-licensed) is replaced by Flyway ([ADR-0006](docs/adr/0006-version-pinning.md)).
