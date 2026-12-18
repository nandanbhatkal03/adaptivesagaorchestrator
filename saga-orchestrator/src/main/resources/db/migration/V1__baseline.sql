-- saga-orchestrator baseline schema (owned by orchestrator_svc in orchestrator_db only).
-- Tables follow blueprint §11.4; saga_transition is added by ADR-0007 §2.

-- Durable Saga-level state. version is the optimistic lock; next_wakeup_at is the earliest due retry
-- or timeout of any step/compensation (ADR-0007 §3), polled by the scheduler.
CREATE TABLE saga_instance (
    saga_id        uuid        PRIMARY KEY,
    saga_type      varchar(32) NOT NULL,
    business_key   varchar(64) NOT NULL UNIQUE,
    status         varchar(32) NOT NULL CHECK (status IN (
                       'STARTED', 'RUNNING', 'WAITING_FOR_RETRY', 'VERIFYING_OUTCOME', 'COMPENSATING',
                       'COMPLETED', 'FAILED_COMPENSATED', 'FAILED_UNRECOVERABLE', 'MANUAL_INTERVENTION_REQUIRED')),
    recovery_mode  varchar(16) NOT NULL CHECK (recovery_mode IN ('FIXED', 'FAILURE_AWARE')),
    correlation_id uuid        NOT NULL,
    saga_data      json        NOT NULL,
    next_wakeup_at timestamptz,
    created_at     timestamptz NOT NULL,
    updated_at     timestamptz NOT NULL,
    version        bigint      NOT NULL
);

CREATE INDEX saga_instance_wakeup_idx ON saga_instance (next_wakeup_at) WHERE next_wakeup_at IS NOT NULL;

-- Per-step forward execution. attempt_count counts commands sent for this step (same idempotency key).
CREATE TABLE saga_step_execution (
    step_execution_id  uuid        PRIMARY KEY,
    saga_id            uuid        NOT NULL REFERENCES saga_instance (saga_id),
    step_name          varchar(32) NOT NULL,
    step_order         smallint    NOT NULL CHECK (step_order > 0),
    status             varchar(32) NOT NULL CHECK (status IN (
                           'PENDING', 'COMMAND_PUBLISHED', 'IN_PROGRESS', 'SUCCEEDED', 'RETRY_SCHEDULED',
                           'UNKNOWN_OUTCOME', 'FAILED', 'COMPENSATION_PENDING', 'COMPENSATED', 'COMPENSATION_FAILED')),
    attempt_count      integer     NOT NULL CHECK (attempt_count >= 0),
    last_error_class   varchar(64),
    last_error_code    varchar(64),
    command_message_id uuid,
    first_attempt_at   timestamptz,
    in_progress_at     timestamptz,
    next_attempt_at    timestamptz,
    started_at         timestamptz,
    completed_at       timestamptz,
    UNIQUE (saga_id, step_name),
    UNIQUE (saga_id, step_order)
);

-- Compensation of one previously SUCCEEDED step; at most one per step.
CREATE TABLE compensation_execution (
    compensation_id    uuid        PRIMARY KEY,
    saga_id            uuid        NOT NULL REFERENCES saga_instance (saga_id),
    step_name          varchar(32) NOT NULL,
    status             varchar(16) NOT NULL CHECK (status IN ('PENDING', 'COMPENSATED', 'FAILED')),
    attempt_count      integer     NOT NULL CHECK (attempt_count >= 0),
    last_error         varchar(512),
    command_message_id uuid,
    first_attempt_at   timestamptz,
    in_progress_at     timestamptz,
    next_attempt_at    timestamptz,
    completed_at       timestamptz,
    UNIQUE (saga_id, step_name)
);

-- Append-only audit of every Saga- and step-level transition, in commit order (ADR-0007 §2).
CREATE TABLE saga_transition (
    transition_id bigint       GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    saga_id       uuid         NOT NULL REFERENCES saga_instance (saga_id),
    scope         varchar(8)   NOT NULL CHECK (scope IN ('SAGA', 'STEP')),
    step_name     varchar(32),
    from_status   varchar(32),
    to_status     varchar(32)  NOT NULL,
    reason        varchar(256) NOT NULL,
    occurred_at   timestamptz  NOT NULL,
    CHECK ((scope = 'STEP') = (step_name IS NOT NULL))
);

CREATE INDEX saga_transition_saga_idx ON saga_transition (saga_id, transition_id);

-- Every recovery-policy decision with the inputs and policy version that produced it.
CREATE TABLE recovery_decision (
    decision_id     uuid         PRIMARY KEY,
    saga_id         uuid         NOT NULL REFERENCES saga_instance (saga_id),
    step_name       varchar(32)  NOT NULL,
    step_action     varchar(16)  NOT NULL CHECK (step_action IN ('EXECUTE', 'COMPENSATE')),
    failure_class   varchar(64)  NOT NULL,
    selected_action varchar(32)  NOT NULL CHECK (selected_action IN (
                        'RETRY', 'DEFER', 'VERIFY_OUTCOME', 'COMPENSATE', 'ESCALATE', 'IGNORE_DUPLICATE')),
    attempt         integer      NOT NULL CHECK (attempt > 0),
    delay_ms        bigint       CHECK (delay_ms >= 0),
    recovery_mode   varchar(16)  NOT NULL,
    policy_version  varchar(32)  NOT NULL,
    reason          varchar(512) NOT NULL,
    decision_time   timestamptz  NOT NULL
);

CREATE INDEX recovery_decision_saga_idx ON recovery_decision (saga_id, decision_time);

-- Unresolved recovery cases (ADR-0003). resolved_* stay null until the audited admin API (M6).
CREATE TABLE manual_intervention (
    case_id         uuid         PRIMARY KEY,
    saga_id         uuid         NOT NULL REFERENCES saga_instance (saga_id),
    step_name       varchar(32)  NOT NULL,
    reason          varchar(512) NOT NULL,
    created_at      timestamptz  NOT NULL,
    resolved_at     timestamptz,
    resolution_note varchar(1024)
);

CREATE INDEX manual_intervention_open_idx ON manual_intervention (created_at) WHERE resolved_at IS NULL;

-- Commands written in the same transaction as the decision; the relay publishes them (ADR-0005).
CREATE TABLE orchestrator_outbox (
    message_id   uuid         PRIMARY KEY,
    saga_id      uuid         NOT NULL,
    message_type varchar(64)  NOT NULL,
    exchange     varchar(128) NOT NULL,
    routing_key  varchar(128) NOT NULL,
    envelope     json         NOT NULL,
    created_at   timestamptz  NOT NULL DEFAULT now(),
    published_at timestamptz
);

CREATE INDEX orchestrator_outbox_unpublished_idx ON orchestrator_outbox (created_at) WHERE published_at IS NULL;

-- One row per received reply message ID. processing_status records whether the reply was applied or
-- rejected as stale/illegal (T11), so a redelivery is never applied twice.
CREATE TABLE orchestrator_inbox (
    message_id        uuid        PRIMARY KEY,
    consumer_name     varchar(64) NOT NULL,
    message_type      varchar(64) NOT NULL,
    saga_id           uuid        NOT NULL,
    processing_status varchar(16) NOT NULL CHECK (processing_status IN ('APPLIED', 'STALE')),
    received_at       timestamptz NOT NULL DEFAULT now()
);
