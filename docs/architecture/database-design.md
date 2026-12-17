# Database design

One PostgreSQL 18 server holds one database per service. Each service connects with **its own login role**, which owns its database. `CONNECT` is revoked from `PUBLIC`, so no role can open another service's database. This was verified on 2026-12-17: `order_svc` connecting to `inventory_db` fails with "User does not have CONNECT privilege". Schemas are created only by each service's Flyway migrations (ADR-0006); Hibernate only validates them.

| Database | Role | Owner service | Created in |
|---|---|---|---|
| `orchestrator_db` | `orchestrator_svc` | saga-orchestrator | Database M3, tables M4 |
| `order_db` | `order_svc` | order-service | M3 |
| `inventory_db` | `inventory_svc` | inventory-service | M3 |
| `payment_db` | `payment_svc` | payment-service | M3 |

All timestamps are `timestamptz`, and every service JVM runs in UTC.

## Tables in every participant (ADR-0005)

| Table | Key | Purpose |
|---|---|---|
| `inbox_message` | `message_id` (PK) | A repeated delivery of the same message is detected by the PK |
| `idempotency_record` | `idempotency_key` (PK) | One row per business operation. It stores the outcome (`COMMITTED`/`REJECTED`) and the result, so a retry re-sends the stored result (invariant 4) |
| `outbox_message` | `message_id` (PK); partial index on `created_at` where `published_at is null` | Messages written in the same transaction as the business change. The relay publishes them and sets `published_at`. `envelope` is `json`, not `jsonb`, so the exact bytes are kept |

## order-service (`order_db`)

| Table | Notes |
|---|---|
| `customer_order` | `status` ∈ PENDING, APPROVED, CANCELLED, REJECTED; `total_amount numeric(19,2) >= 0`; `version` for optimistic locking |
| `order_line` | PK (`order_id`, `line_no`); `quantity > 0` |

## inventory-service (`inventory_db`)

| Table | Notes |
|---|---|
| `product_stock` | `available >= 0` and `reserved >= 0` as `CHECK` constraints, so stock can never go negative, even under concurrent orders (T10) |
| `stock_reservation` | `order_id UNIQUE` (at most one reservation per order); `status` ∈ RESERVED, RELEASED; `released_at` is set exactly when RELEASED |
| `reservation_line` | PK (`reservation_id`, `sku`); `quantity > 0`; FK to `product_stock` |

## payment-service (`payment_db`)

| Table | Notes |
|---|---|
| `payment` | `order_id UNIQUE` (at most one payment per order); `amount > 0`; `status` ∈ AUTHORIZED, DECLINED, REFUNDED |

## orchestrator (`orchestrator_db`, M4)

These follow blueprint §11.4: `saga_instance` (with `version`), `saga_step_execution`, `recovery_decision`, `orchestrator_outbox`, `orchestrator_inbox`, `compensation_execution`, `manual_intervention`. The design is detailed in M4, together with the indexes the scheduler polls (`next_attempt_at`).

## Constraints tested in M3

Each service's `*ServiceApplicationIT` checks:
- order: a zero quantity is rejected
- inventory: stock cannot go negative, and only one reservation per order
- payment: a non-positive amount is rejected, and only one payment per order
- every service: a duplicate idempotency key is rejected
