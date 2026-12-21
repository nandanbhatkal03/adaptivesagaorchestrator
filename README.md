# adaptivesagaorchestrator

**Failure-Aware Adaptive Saga Orchestration for Reliable Distributed Transactions in Event-Driven Microservices**: a research prototype in Java 25, Spring Boot 4.1, RabbitMQ 4.4 and PostgreSQL 18.

> **Status: milestone M4 (fixed-policy baseline B0).** An order Saga runs end to end through the gateway, the orchestrator and the three participants over RabbitMQ, with durable state, retries with backoff, reverse-order compensation and escalation to manual intervention. The failure-aware policy (P1) arrives in M5. No experiment results exist yet.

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
| `order-service/`, `inventory-service/`, `payment-service/` | Participant services (hexagonal packages; Flyway schemas; command handlers with inbox, idempotency and outbox) |
| `saga-orchestrator/` | Saga engine, state machine, B0 recovery policy, scheduler, REST API |
| `api-gateway/` | Spring Cloud Gateway (WebMVC) routes to the orchestrator and order-service |
| `testing/integration/` | End-to-end tests that run the five real jars; Bruno request collection (`bruno/`) |
| `infrastructure/` | Podman Compose file, PostgreSQL init, RabbitMQ topology |
| `scripts/` | Build, start/stop and test scripts (bash; on Windows use Git Bash) |
| `docs/adr/` | Architecture decisions 0001–0007 |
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

# 5. Run the B0 demo: starts all five services (payment with the `fault` profile), sends four
#    orders through the gateway (T01 success, T02 transient payment failure, T04 out of stock,
#    T04 payment declined) and prints each Saga's state sequence
scripts/demo-baseline.sh

# 6. Stop (add --purge to delete the data volumes)
scripts/stop-local.sh
```

`clean verify` also runs the end-to-end module (about 75 s; it starts its own PostgreSQL and RabbitMQ containers). Skip it with `./mvnw verify -DskipE2E`. Steps 2–6 were re-run for M4 on 2026-12-18.

The POSIX `./mvnw -B test` was also verified on Linux (Temurin 25 on Ubuntu 24.04, with `unzip`) on 2026-12-18. The `Jenkinsfile` runs on the local Jenkins described below.

Default local ports, all bound to 127.0.0.1:
- PostgreSQL 5432
- RabbitMQ 5672 and 15672 (management)
- api-gateway 8080, order-service 8081, inventory-service 8082, payment-service 8083, saga-orchestrator 8084

Each service exposes `/actuator/health/{liveness,readiness}`.

## API (through the gateway, port 8080)

| Method and path | Routed to | Result |
|---|---|---|
| `POST /api/orders` | orchestrator | 202 with `{sagaId, orderId, status, sagaUrl, orderUrl}` and `Location: /api/sagas/{sagaId}`; 400 on invalid input |
| `GET /api/sagas/{sagaId}` | orchestrator | Saga status, steps and transition history |
| `GET /api/orders/{orderId}` | order-service | Order status and lines |

```bash
curl -s -X POST http://127.0.0.1:8080/api/orders -H 'Content-Type: application/json'   -d '{"customerId":"c-1","lines":[{"sku":"SKU-APPLE","quantity":2}],"total":{"amount":3.00,"currency":"EUR"}}'
```

OpenAPI: `http://127.0.0.1:8084/v3/api-docs`. Sample requests: `testing/integration/bruno/` (not yet run with Bruno).

## Local CI (Jenkins)

A local Jenkins controller and one agent run the repository `Jenkinsfile` (`infrastructure/ci/`, images pinned in [ADR-0006](docs/adr/0006-version-pinning.md)). The job clones this folder through a read-only mount, so it builds only **committed** work on a local branch. The agent uses the Podman machine's API, so Testcontainers and the end-to-end tests run inside the pipeline.

```bash
cp infrastructure/ci/.env.example infrastructure/ci/.env   # set the admin password (git-ignored)
scripts/start-ci.sh                       # build the images, start, wait until the agent is online
scripts/ci-build.sh [branch]              # run the pipeline (default: current branch) and wait for the result
scripts/stop-ci.sh                        # stop (add --purge to delete Jenkins data and the Maven cache)
```

UI: `http://127.0.0.1:8090`, user `admin`. Start the Podman machine from your home folder, not from inside the repository; otherwise its helper processes lock the folder they started in.

## Configuration

All service settings come from environment variables: `SERVER_PORT`, `DB_URL`, `DB_USER`, `DB_PASSWORD`, `DB_POOL_SIZE`, and the RabbitMQ connection (`RABBITMQ_*`). The gateway reads `ORCHESTRATOR_URL` and `ORDER_SERVICE_URL`. The orchestrator's retry budget is under `saga.recovery.*` (ADR-0007 §6). No secret has a default value, and secrets live only in the git-ignored `.env`. Services run in UTC.

## README checklist (blueprint §18)

- [x] Overview and abstract (above; full text in the blueprint)
- [ ] Problem statement and objectives (`docs/proposal/`, to do)
- [x] Architecture and Saga state diagrams (`docs/architecture/`)
- [x] Prerequisites and licence information
- [x] Local setup instructions (verified commands only)
- [x] Environment variable example file without secrets
- [x] Build and test commands
- [x] API documentation and sample requests (springdoc + Bruno collection)
- [ ] Failure scenarios and how to run them (M6–M7)
- [ ] Experiment protocol and metric definitions (metrics: [evaluation-metrics](docs/testing/evaluation-metrics.md); protocol in M8)
- [ ] Results with configuration and raw data (M8)
- [x] Known limitations ([tech-debt](docs/tech-debt.md)) and future work
- [x] Research citations ([references](docs/literature-review/references.md))

## Licence

Apache-2.0 (see `LICENSE`). Every dependency is open source. Liquibase 5.x (FSL-licensed) is replaced by Flyway ([ADR-0006](docs/adr/0006-version-pinning.md)).
