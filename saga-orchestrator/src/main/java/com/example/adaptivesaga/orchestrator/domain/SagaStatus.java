package com.example.adaptivesaga.orchestrator.domain;

/** Saga-level states (ADR-0003). Only {@code SagaStateMachine} changes them. */
public enum SagaStatus {
    STARTED(false),
    RUNNING(false),
    WAITING_FOR_RETRY(false),
    VERIFYING_OUTCOME(false),
    COMPENSATING(false),
    COMPLETED(true),
    FAILED_COMPENSATED(true),
    FAILED_UNRECOVERABLE(true),
    /** Terminal for metrics; leaves only through the audited admin API (M6). */
    MANUAL_INTERVENTION_REQUIRED(true);

    private final boolean terminal;

    SagaStatus(boolean terminal) {
        this.terminal = terminal;
    }

    public boolean isTerminal() {
        return terminal;
    }
}
