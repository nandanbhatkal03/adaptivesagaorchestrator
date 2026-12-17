-- order-service baseline schema (owned by order_svc in order_db only).

CREATE TABLE customer_order (
    order_id     uuid          PRIMARY KEY,
    customer_id  varchar(64)   NOT NULL,
    status       varchar(16)   NOT NULL CHECK (status IN ('PENDING', 'APPROVED', 'CANCELLED', 'REJECTED')),
    total_amount numeric(19,2) NOT NULL CHECK (total_amount >= 0),
    currency     char(3)       NOT NULL,
    created_at   timestamptz   NOT NULL DEFAULT now(),
    updated_at   timestamptz   NOT NULL DEFAULT now(),
    version      bigint        NOT NULL DEFAULT 0
);

CREATE TABLE order_line (
    order_id uuid        NOT NULL REFERENCES customer_order (order_id) ON DELETE CASCADE,
    line_no  smallint    NOT NULL CHECK (line_no > 0),
    sku      varchar(64) NOT NULL,
    quantity integer     NOT NULL CHECK (quantity > 0),
    PRIMARY KEY (order_id, line_no)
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
