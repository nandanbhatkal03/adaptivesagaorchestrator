# RabbitMQ topology

`definitions.json` contains exchanges, queues and bindings only. It has **no users or secrets**: the broker user comes from `.env` (`RABBITMQ_DEFAULT_USER`/`RABBITMQ_DEFAULT_PASS`).

The file is **applied after boot** by `scripts/start-local.sh`, with `rabbitmqctl import_definitions /etc/rabbitmq/definitions.json`. Importing is idempotent. It is not imported at boot through `rabbitmq.conf`, because RabbitMQ then skips creating the default user (we saw this happen on 4.4.2). Integration tests apply the same file the same way.

| Exchange | Type | Purpose |
|---|---|---|
| `saga.commands` | direct | Orchestrator → participant commands, routing key `<participant>.command` |
| `saga.events` | topic | Participant → orchestrator replies, routing key `reply.<participant>` |
| `saga.dlx` | direct | Dead-letter exchange; routes to `<queue>.dlq` |

| Queue | Bound to | Notes |
|---|---|---|
| `order.commands` / `inventory.commands` / `payment.commands` | `saga.commands` | Quorum queue, one per participant |
| `orchestrator.replies` | `saga.events` (`reply.*`) | Quorum queue for all replies |
| `<queue>.dlq` | `saga.dlx` | One per work queue |

Every work queue is a **quorum queue** (durable, replicated-log storage) with:

- `x-dead-letter-exchange=saga.dlx` and `x-dead-letter-routing-key=<queue>.dlq`: a consumer that rejects a message without requeueing sends it to the DLQ. Unparseable messages are handled this way (ADR-0005).
- `x-delivery-limit=5`: a message redelivered more than 5 times is dead-lettered, so a poison message cannot loop forever.
- `x-dead-letter-strategy=at-least-once` with `x-overflow=reject-publish`: dead-lettering itself does not lose messages.

The names are mirrored in `common-contracts` (`MessagingTopology`, `Participant`). `TopologyDefinitionsTest` fails the build if the two drift apart.

Management UI (local only): http://127.0.0.1:15672
