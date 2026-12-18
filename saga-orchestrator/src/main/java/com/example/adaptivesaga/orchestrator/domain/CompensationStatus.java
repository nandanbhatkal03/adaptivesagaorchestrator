package com.example.adaptivesaga.orchestrator.domain;

/** Result of one compensation; the owning step's {@link StepStatus} summarises it (ADR-0003). */
public enum CompensationStatus {
    /** Not yet confirmed: waiting to start, waiting for a reply, or waiting for a retry. */
    PENDING,
    COMPENSATED,
    /** Retries used up or permanently rejected; the step becomes {@code COMPENSATION_FAILED}. */
    FAILED
}
