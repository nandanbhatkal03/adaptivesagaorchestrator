-- inventory-service baseline schema (owned by inventory_svc in inventory_db only).

-- Stock levels. The CHECK constraints make negative stock impossible even under concurrency (T10).
CREATE TABLE product_stock (
    sku       varchar(64) PRIMARY KEY,
    available integer     NOT NULL CHECK (available >= 0),
    reserved  integer     NOT NULL DEFAULT 0 CHECK (reserved >= 0),
    version   bigint      NOT NULL DEFAULT 0
);

-- At most one reservation per order (one business effect per operation).
CREATE TABLE stock_reservation (
    reservation_id uuid        PRIMARY KEY,
    order_id       uuid        NOT NULL UNIQUE,
    status         varchar(16) NOT NULL CHECK (status IN ('RESERVED', 'RELEASED')),
    created_at     timestamptz NOT NULL DEFAULT now(),
    released_at    timestamptz,
    CHECK ((status = 'RELEASED') = (released_at IS NOT NULL))
);

CREATE TABLE reservation_line (
    reservation_id uuid        NOT NULL REFERENCES stock_reservation (reservation_id) ON DELETE CASCADE,
    sku            varchar(64) NOT NULL REFERENCES product_stock (sku),
    quantity       integer     NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (reservation_id, sku)
);

-- Inbox / idempotency / outbox (ADR-0005). Same shape in every participant; intentionally duplicated.

-- One row per received message ID: a second delivery of the same message is detected here.
CREATE TABLE inbox_message (
    message_id   uuid        PRIMARY KEY,
    message_type varchar(64) NOT NULL,
    saga_id      uuid        NOT NULL,
    received_at  timestamptz NOT NULL DEFAULT now()
);

-- One row per business operation: a retry with the same key returns the recorded result (invariant 4).
CREATE TABLE idempotency_record (
    idempotency_key varchar(200) PRIMARY KEY,
    saga_id         uuid         NOT NULL,
    step_name       varchar(64)  NOT NULL,
    outcome         varchar(16)  NOT NULL CHECK (outcome IN ('COMMITTED', 'REJECTED')),
    result_type     varchar(64)  NOT NULL,
    result_payload  json         NOT NULL,
    created_at      timestamptz  NOT NULL DEFAULT now()
);

-- Outgoing messages written in the same transaction as the business change; the relay publishes them.
-- envelope is stored as json (not jsonb) so the exact encoded bytes are preserved.
CREATE TABLE outbox_message (
    message_id   uuid         PRIMARY KEY,
    saga_id      uuid         NOT NULL,
    message_type varchar(64)  NOT NULL,
    exchange     varchar(128) NOT NULL,
    routing_key  varchar(128) NOT NULL,
    envelope     json         NOT NULL,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    published_at timestamptz
);

CREATE INDEX outbox_message_unpublished_idx ON outbox_message (created_at) WHERE published_at IS NULL;
