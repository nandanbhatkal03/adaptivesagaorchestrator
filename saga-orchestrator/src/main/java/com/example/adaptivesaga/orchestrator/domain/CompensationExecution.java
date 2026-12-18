package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Compensation of one step that had {@code SUCCEEDED} (ADR-0003). It has its own attempt count and
 * idempotency key ({@code COMPENSATE}); the step's status summarises its latest result.
 */
public final class CompensationExecution {

    private final UUID id;
    private final StepName stepName;
    private CompensationStatus status;
    private int attemptCount;
    private String lastError;
    private UUID commandMessageId;
    private Instant firstAttemptAt;
    private Instant inProgressAt;
    private Instant nextAttemptAt;
    private Instant completedAt;

    private CompensationExecution(UUID id, StepName stepName, CompensationStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.stepName = Objects.requireNonNull(stepName, "stepName");
        this.status = Objects.requireNonNull(status, "status");
    }

    public static CompensationExecution pending(UUID id, StepName stepName) {
        return new CompensationExecution(id, stepName, CompensationStatus.PENDING);
    }

    /** Rebuilds a compensation from storage; no rule is re-checked. */
    public static CompensationExecution rehydrate(
            UUID id,
            StepName stepName,
            CompensationStatus status,
            int attemptCount,
            String lastError,
            UUID commandMessageId,
            Instant firstAttemptAt,
            Instant inProgressAt,
            Instant nextAttemptAt,
            Instant completedAt) {
        CompensationExecution c = new CompensationExecution(id, stepName, status);
        c.attemptCount = attemptCount;
        c.lastError = lastError;
        c.commandMessageId = commandMessageId;
        c.firstAttemptAt = firstAttemptAt;
        c.inProgressAt = inProgressAt;
        c.nextAttemptAt = nextAttemptAt;
        c.completedAt = completedAt;
        return c;
    }

    /** Not started yet: no command has been sent. */
    public boolean notStarted() {
        return status == CompensationStatus.PENDING && attemptCount == 0;
    }

    /** A command is outstanding and no retry is scheduled, so a reply is expected. */
    public boolean awaitsReply() {
        return status == CompensationStatus.PENDING && attemptCount > 0 && nextAttemptAt == null;
    }

    public void recordCommandSent(UUID messageId, Instant now) {
        requirePending();
        attemptCount++;
        commandMessageId = Objects.requireNonNull(messageId, "messageId");
        if (firstAttemptAt == null) {
            firstAttemptAt = now;
        }
        inProgressAt = null;
        nextAttemptAt = null;
    }

    public void recordInProgress(Instant at) {
        inProgressAt = at;
    }

    public void recordFailure(String error, Instant retryAt) {
        requirePending();
        lastError = error;
        inProgressAt = null;
        nextAttemptAt = retryAt;
    }

    public void markCompensated(Instant at) {
        requirePending();
        status = CompensationStatus.COMPENSATED;
        finish(at);
    }

    public void markFailed(String error, Instant at) {
        requirePending();
        status = CompensationStatus.FAILED;
        lastError = error;
        finish(at);
    }

    private void finish(Instant at) {
        completedAt = at;
        inProgressAt = null;
        nextAttemptAt = null;
    }

    private void requirePending() {
        if (status != CompensationStatus.PENDING) {
            throw new IllegalStateException("compensation of " + stepName + " is already " + status);
        }
    }

    public UUID id() {
        return id;
    }

    public StepName stepName() {
        return stepName;
    }

    public CompensationStatus status() {
        return status;
    }

    public int attemptCount() {
        return attemptCount;
    }

    public String lastError() {
        return lastError;
    }

    public UUID commandMessageId() {
        return commandMessageId;
    }

    public Instant firstAttemptAt() {
        return firstAttemptAt;
    }

    public Instant inProgressAt() {
        return inProgressAt;
    }

    public Instant nextAttemptAt() {
        return nextAttemptAt;
    }

    public Instant completedAt() {
        return completedAt;
    }
}
