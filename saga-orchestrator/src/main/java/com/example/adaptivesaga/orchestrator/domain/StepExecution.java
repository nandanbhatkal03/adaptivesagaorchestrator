package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Forward execution of one Saga step. {@link #changeStatus} is reserved for {@code SagaStateMachine}
 * (enforced by ArchUnit); the other mutators record facts that do not change the state.
 */
public final class StepExecution {

    private final UUID id;
    private final StepName name;
    private final int order;
    private StepStatus status;
    private int attemptCount;
    private String lastErrorClass;
    private String lastErrorCode;
    private UUID commandMessageId;
    private Instant firstAttemptAt;
    private Instant inProgressAt;
    private Instant nextAttemptAt;
    private Instant startedAt;
    private Instant completedAt;

    private StepExecution(UUID id, StepName name, int order, StepStatus status) {
        this.id = Objects.requireNonNull(id, "id");
        this.name = Objects.requireNonNull(name, "name");
        this.order = order;
        this.status = Objects.requireNonNull(status, "status");
    }

    public static StepExecution pending(UUID id, StepName name, int order) {
        return new StepExecution(id, name, order, StepStatus.PENDING);
    }

    /** Rebuilds a step from storage; no rule is re-checked. */
    public static StepExecution rehydrate(
            UUID id,
            StepName name,
            int order,
            StepStatus status,
            int attemptCount,
            String lastErrorClass,
            String lastErrorCode,
            UUID commandMessageId,
            Instant firstAttemptAt,
            Instant inProgressAt,
            Instant nextAttemptAt,
            Instant startedAt,
            Instant completedAt) {
        StepExecution step = new StepExecution(id, name, order, status);
        step.attemptCount = attemptCount;
        step.lastErrorClass = lastErrorClass;
        step.lastErrorCode = lastErrorCode;
        step.commandMessageId = commandMessageId;
        step.firstAttemptAt = firstAttemptAt;
        step.inProgressAt = inProgressAt;
        step.nextAttemptAt = nextAttemptAt;
        step.startedAt = startedAt;
        step.completedAt = completedAt;
        return step;
    }

    /** Only {@code SagaStateMachine} may call this. */
    public void changeStatus(StepStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus, "newStatus");
    }

    /** A command (first attempt or retry, same idempotency key) was written to the outbox. */
    public void recordCommandSent(UUID messageId, Instant now) {
        attemptCount++;
        commandMessageId = Objects.requireNonNull(messageId, "messageId");
        if (firstAttemptAt == null) {
            firstAttemptAt = now;
            startedAt = now;
        }
        inProgressAt = null;
        nextAttemptAt = null;
    }

    /** The broker confirmed the latest command; the timeout clock starts now. */
    public void recordInProgress(Instant at) {
        inProgressAt = at;
    }

    public void recordFailure(String errorClass, String errorCode) {
        lastErrorClass = errorClass;
        lastErrorCode = errorCode;
        inProgressAt = null;
    }

    public void scheduleRetry(Instant at) {
        nextAttemptAt = Objects.requireNonNull(at, "at");
    }

    public void recordFinished(Instant at) {
        completedAt = at;
        inProgressAt = null;
        nextAttemptAt = null;
    }

    public UUID id() {
        return id;
    }

    public StepName name() {
        return name;
    }

    public int order() {
        return order;
    }

    public StepStatus status() {
        return status;
    }

    public int attemptCount() {
        return attemptCount;
    }

    public String lastErrorClass() {
        return lastErrorClass;
    }

    public String lastErrorCode() {
        return lastErrorCode;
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

    public Instant startedAt() {
        return startedAt;
    }

    public Instant completedAt() {
        return completedAt;
    }
}
