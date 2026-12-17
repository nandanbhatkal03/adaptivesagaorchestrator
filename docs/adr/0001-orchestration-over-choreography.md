# ADR-0001: Orchestration over choreography

- Status: Accepted
- Date: 2026-12-17

## Context

The order workflow (CreateOrder → ReserveInventory → AuthorizePayment → Complete, with Shipping added later) spans services that each own their database. The research questions need, for every Saga, a single durable record of step status, attempt history, recovery decisions and compensation progress. They also need that record to survive an orchestrator restart.

In choreography each service reacts to events and no component holds the whole Saga state. Recovery decisions would then be spread across services, which makes a failure policy hard to swap (B0 versus P1/P2) and hard to audit.

## Decision

Use a central Saga orchestrator. It owns the Saga state machine, applies the recovery policy, and sends commands to participants over RabbitMQ. Participants own only their business data and know nothing about the Saga's sequence.

## Consequences

- One place to swap the recovery policy, so the experiments isolate the policy as the only variable.
- One durable audit trail per Saga (`saga_instance`, `saga_step_execution`, `recovery_decision`).
- The orchestrator is a single point of coordination. The prototype accepts this: high availability is out of scope (blueprint §15.2). Restart recovery is in scope.
- The orchestrator must not read participant tables. It learns about outcomes only from messages and the participants' operation-status endpoint.

## Sources

- H. Garcia-Molina and K. Salem, "Sagas", ACM SIGMOD 1987: the original Saga model.
- Megargel et al. (2021) for the trade-off framework. This ADR cites it for the trade-offs, not as proof that orchestration is better (validity report §4.7).
- Blueprint §2.2 and §11.2.
