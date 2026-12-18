package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/**
 * The Saga aggregate: Saga-level state, its steps and compensations, and the audit records produced by the
 * current unit of work. {@link #changeStatus} is reserved for {@code SagaStateMachine} (enforced by
 * ArchUnit). The {@code pending*} lists are written by the repository in the same transaction and then
 * cleared.
 */
public final class SagaInstance {

    private final UUID id;
    private final String sagaType;
    private final String businessKey;
    private final String recoveryMode;
    private final UUID correlationId;
    private final OrderSagaData data;
    private final Instant createdAt;
    private final Long version;
    private final List<StepExecution> steps;
    private final List<CompensationExecution> compensations;
    private SagaStatus status;
    private Instant updatedAt;
    private Instant nextWakeupAt;

    private final List<SagaTransition> pendingTransitions = new ArrayList<>();
    private final List<RecoveryDecisionRecord> pendingDecisions = new ArrayList<>();
    private final List<ManualInterventionCase> pendingManualCases = new ArrayList<>();
    private final List<OutgoingCommand> pendingCommands = new ArrayList<>();

    private SagaInstance(
            UUID id,
            String sagaType,
            String businessKey,
            String recoveryMode,
            UUID correlationId,
            OrderSagaData data,
            SagaStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant nextWakeupAt,
            Long version,
            List<StepExecution> steps,
            List<CompensationExecution> compensations) {
        this.id = Objects.requireNonNull(id, "id");
        this.sagaType = Objects.requireNonNull(sagaType, "sagaType");
        this.businessKey = Objects.requireNonNull(businessKey, "businessKey");
        this.recoveryMode = Objects.requireNonNull(recoveryMode, "recoveryMode");
        this.correlationId = Objects.requireNonNull(correlationId, "correlationId");
        this.data = Objects.requireNonNull(data, "data");
        this.status = Objects.requireNonNull(status, "status");
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt");
        this.nextWakeupAt = nextWakeupAt;
        this.version = version;
        this.steps = new ArrayList<>(steps);
        this.steps.sort(Comparator.comparingInt(StepExecution::order));
        this.compensations = new ArrayList<>(compensations);
    }

    /** A new order Saga in {@code STARTED}, with one {@code PENDING} step per definition step. */
    public static SagaInstance start(
            UUID id,
            UUID correlationId,
            OrderSagaData data,
            String recoveryMode,
            List<StepExecution> steps,
            Instant now) {
        SagaInstance saga = new SagaInstance(
                id,
                OrderSagaDefinition.SAGA_TYPE,
                data.orderId().toString(),
                recoveryMode,
                correlationId,
                data,
                SagaStatus.STARTED,
                now,
                now,
                null,
                null,
                steps,
                List.of());
        saga.pendingTransitions.add(
                new SagaTransition(TransitionScope.SAGA, null, null, SagaStatus.STARTED.name(), "saga created", now));
        return saga;
    }

    /** Rebuilds a Saga from storage; no rule is re-checked. */
    public static SagaInstance rehydrate(
            UUID id,
            String sagaType,
            String businessKey,
            String recoveryMode,
            UUID correlationId,
            OrderSagaData data,
            SagaStatus status,
            Instant createdAt,
            Instant updatedAt,
            Instant nextWakeupAt,
            long version,
            List<StepExecution> steps,
            List<CompensationExecution> compensations) {
        return new SagaInstance(
                id,
                sagaType,
                businessKey,
                recoveryMode,
                correlationId,
                data,
                status,
                createdAt,
                updatedAt,
                nextWakeupAt,
                version,
                steps,
                compensations);
    }

    /** Only {@code SagaStateMachine} may call this. */
    public void changeStatus(SagaStatus newStatus) {
        this.status = Objects.requireNonNull(newStatus, "newStatus");
    }

    public void recordTransition(SagaTransition transition) {
        pendingTransitions.add(Objects.requireNonNull(transition, "transition"));
    }

    public void recordDecision(RecoveryDecisionRecord decision) {
        pendingDecisions.add(Objects.requireNonNull(decision, "decision"));
    }

    public void openManualIntervention(ManualInterventionCase manualCase) {
        pendingManualCases.add(Objects.requireNonNull(manualCase, "manualCase"));
    }

    public void send(OutgoingCommand command) {
        pendingCommands.add(Objects.requireNonNull(command, "command"));
    }

    public void addCompensation(CompensationExecution compensation) {
        if (compensation(compensation.stepName()).isPresent()) {
            throw new IllegalStateException("compensation of " + compensation.stepName() + " already exists");
        }
        compensations.add(compensation);
    }

    public void touch(Instant now) {
        updatedAt = now;
    }

    public void setNextWakeupAt(Instant at) {
        nextWakeupAt = at;
    }

    /** Called by the repository after the unit of work has been written. */
    public void clearPending() {
        pendingTransitions.clear();
        pendingDecisions.clear();
        pendingManualCases.clear();
        pendingCommands.clear();
    }

    public StepExecution step(StepName name) {
        return steps.stream()
                .filter(s -> s.name() == name)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("no step " + name + " in saga " + id));
    }

    public Optional<CompensationExecution> compensation(StepName name) {
        return compensations.stream().filter(c -> c.stepName() == name).findFirst();
    }

    public boolean isNew() {
        return version == null;
    }

    public UUID id() {
        return id;
    }

    public String sagaType() {
        return sagaType;
    }

    public String businessKey() {
        return businessKey;
    }

    public String recoveryMode() {
        return recoveryMode;
    }

    public UUID correlationId() {
        return correlationId;
    }

    public OrderSagaData data() {
        return data;
    }

    public SagaStatus status() {
        return status;
    }

    public Instant createdAt() {
        return createdAt;
    }

    public Instant updatedAt() {
        return updatedAt;
    }

    public Instant nextWakeupAt() {
        return nextWakeupAt;
    }

    public Long version() {
        return version;
    }

    public List<StepExecution> steps() {
        return Collections.unmodifiableList(steps);
    }

    public List<CompensationExecution> compensations() {
        return Collections.unmodifiableList(compensations);
    }

    public List<SagaTransition> pendingTransitions() {
        return Collections.unmodifiableList(pendingTransitions);
    }

    public List<RecoveryDecisionRecord> pendingDecisions() {
        return Collections.unmodifiableList(pendingDecisions);
    }

    public List<ManualInterventionCase> pendingManualCases() {
        return Collections.unmodifiableList(pendingManualCases);
    }

    public List<OutgoingCommand> pendingCommands() {
        return Collections.unmodifiableList(pendingCommands);
    }
}
