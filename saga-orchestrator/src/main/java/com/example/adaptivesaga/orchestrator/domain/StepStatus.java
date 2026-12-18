package com.example.adaptivesaga.orchestrator.domain;

/** Step-level states (ADR-0003), including {@code COMPENSATION_FAILED} (correction C4). */
public enum StepStatus {
    PENDING,
    COMMAND_PUBLISHED,
    IN_PROGRESS,
    SUCCEEDED,
    RETRY_SCHEDULED,
    UNKNOWN_OUTCOME,
    FAILED,
    COMPENSATION_PENDING,
    COMPENSATED,
    COMPENSATION_FAILED;

    /** A command for this step is outstanding, so a reply for it is expected. */
    public boolean awaitsReply() {
        return this == COMMAND_PUBLISHED || this == IN_PROGRESS;
    }
}
