package com.example.adaptivesaga.orchestrator.state;

import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.COMPENSATING;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.COMPLETED;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.FAILED_COMPENSATED;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.FAILED_UNRECOVERABLE;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.MANUAL_INTERVENTION_REQUIRED;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.RUNNING;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.STARTED;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.VERIFYING_OUTCOME;
import static com.example.adaptivesaga.orchestrator.domain.SagaStatus.WAITING_FOR_RETRY;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.COMMAND_PUBLISHED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.COMPENSATED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.COMPENSATION_FAILED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.COMPENSATION_PENDING;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.FAILED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.IN_PROGRESS;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.PENDING;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.RETRY_SCHEDULED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.SUCCEEDED;
import static com.example.adaptivesaga.orchestrator.domain.StepStatus.UNKNOWN_OUTCOME;

import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.SagaTransition;
import com.example.adaptivesaga.orchestrator.domain.StepExecution;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import com.example.adaptivesaga.orchestrator.domain.TransitionScope;
import java.time.Instant;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

/**
 * The only component that changes Saga or step states (ADR-0003, rule 1). Every legal transition is listed
 * below and must match the edges of {@code docs/architecture/state-machine.mmd} exactly; a test parses
 * the diagram to keep them in step. A transition not listed throws {@link IllegalTransitionException} and
 * leaves the aggregate unchanged, so late or replayed events (T11) can never move a Saga backwards.
 *
 * <p>Pure: no I/O and no clock; the caller passes the time.
 */
public final class SagaStateMachine {

    private static final Map<SagaStatus, Set<SagaStatus>> SAGA = new EnumMap<>(SagaStatus.class);
    private static final Map<StepStatus, Set<StepStatus>> STEP = new EnumMap<>(StepStatus.class);

    static {
        for (SagaStatus s : SagaStatus.values()) {
            SAGA.put(s, EnumSet.noneOf(SagaStatus.class));
        }
        saga(STARTED, RUNNING);
        saga(RUNNING, RUNNING, COMPLETED, WAITING_FOR_RETRY, VERIFYING_OUTCOME, COMPENSATING, FAILED_UNRECOVERABLE);
        saga(RUNNING, MANUAL_INTERVENTION_REQUIRED);
        saga(WAITING_FOR_RETRY, RUNNING, COMPENSATING, MANUAL_INTERVENTION_REQUIRED);
        saga(VERIFYING_OUTCOME, RUNNING, COMPENSATING, MANUAL_INTERVENTION_REQUIRED);
        saga(COMPENSATING, COMPENSATING, FAILED_COMPENSATED, MANUAL_INTERVENTION_REQUIRED);
        saga(MANUAL_INTERVENTION_REQUIRED, RUNNING, COMPENSATING);

        for (StepStatus s : StepStatus.values()) {
            STEP.put(s, EnumSet.noneOf(StepStatus.class));
        }
        step(PENDING, COMMAND_PUBLISHED);
        step(COMMAND_PUBLISHED, IN_PROGRESS);
        step(IN_PROGRESS, SUCCEEDED, FAILED, RETRY_SCHEDULED, UNKNOWN_OUTCOME);
        step(RETRY_SCHEDULED, COMMAND_PUBLISHED, FAILED);
        step(UNKNOWN_OUTCOME, SUCCEEDED, RETRY_SCHEDULED, FAILED);
        step(SUCCEEDED, COMPENSATION_PENDING);
        step(COMPENSATION_PENDING, COMPENSATION_PENDING, COMPENSATED, COMPENSATION_FAILED);
    }

    private static void saga(SagaStatus from, SagaStatus... to) {
        SAGA.get(from).addAll(Set.of(to));
    }

    private static void step(StepStatus from, StepStatus... to) {
        STEP.get(from).addAll(Set.of(to));
    }

    public static boolean isLegal(SagaStatus from, SagaStatus to) {
        return SAGA.get(from).contains(to);
    }

    public static boolean isLegal(StepStatus from, StepStatus to) {
        return STEP.get(from).contains(to);
    }

    /** Copy of the Saga-level table, for the diagram test. */
    public static Map<SagaStatus, Set<SagaStatus>> sagaTransitions() {
        Map<SagaStatus, Set<SagaStatus>> copy = new EnumMap<>(SagaStatus.class);
        SAGA.forEach((k, v) -> copy.put(k, Set.copyOf(v)));
        return copy;
    }

    /** Copy of the step-level table, for the diagram test. */
    public static Map<StepStatus, Set<StepStatus>> stepTransitions() {
        Map<StepStatus, Set<StepStatus>> copy = new EnumMap<>(StepStatus.class);
        STEP.forEach((k, v) -> copy.put(k, Set.copyOf(v)));
        return copy;
    }

    /** Moves the Saga to {@code to} and records the transition, or throws if the edge is not legal. */
    public void moveSaga(SagaInstance saga, SagaStatus to, String reason, Instant at) {
        SagaStatus from = saga.status();
        if (!isLegal(from, to)) {
            throw new IllegalTransitionException("saga " + saga.id() + ": " + from + " -> " + to + " is not allowed");
        }
        saga.changeStatus(to);
        saga.touch(at);
        saga.recordTransition(new SagaTransition(TransitionScope.SAGA, null, from.name(), to.name(), reason, at));
    }

    /** Moves one step to {@code to} and records the transition, or throws if the edge is not legal. */
    public void moveStep(SagaInstance saga, StepExecution step, StepStatus to, String reason, Instant at) {
        StepStatus from = step.status();
        if (!isLegal(from, to)) {
            throw new IllegalTransitionException(
                    "saga " + saga.id() + " step " + step.name() + ": " + from + " -> " + to + " is not allowed");
        }
        step.changeStatus(to);
        saga.touch(at);
        saga.recordTransition(
                new SagaTransition(TransitionScope.STEP, step.name(), from.name(), to.name(), reason, at));
    }
}
