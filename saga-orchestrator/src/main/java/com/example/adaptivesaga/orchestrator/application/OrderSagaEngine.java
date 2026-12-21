package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.OrderRejected;
import com.example.adaptivesaga.contracts.event.PaymentDeclined;
import com.example.adaptivesaga.orchestrator.compensation.CompensationPlanner;
import com.example.adaptivesaga.orchestrator.domain.CompensationExecution;
import com.example.adaptivesaga.orchestrator.domain.CompensationStatus;
import com.example.adaptivesaga.orchestrator.domain.ManualInterventionCase;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaData;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaDefinition;
import com.example.adaptivesaga.orchestrator.domain.OutgoingCommand;
import com.example.adaptivesaga.orchestrator.domain.RecoveryDecisionRecord;
import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.StepDefinition;
import com.example.adaptivesaga.orchestrator.domain.StepDefinition.CompensationDefinition;
import com.example.adaptivesaga.orchestrator.domain.StepExecution;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import com.example.adaptivesaga.orchestrator.recoverypolicy.Failure;
import com.example.adaptivesaga.orchestrator.recoverypolicy.FailureKind;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RecoveryAction;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RecoveryDecision;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RecoveryPolicy;
import com.example.adaptivesaga.orchestrator.recoverypolicy.StepContext;
import com.example.adaptivesaga.orchestrator.state.SagaStateMachine;
import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;
import java.util.stream.Stream;

/**
 * Drives one order Saga: reacts to start, replies, due retries, timeouts and publish confirms by asking
 * the {@link RecoveryPolicy} and applying transitions through the {@link SagaStateMachine}. Commands,
 * decisions and manual-intervention cases are staged on the aggregate; the application writes them in
 * the same transaction.
 *
 * <p>Pure: no I/O, no clock, no randomness. The caller passes the time and the jitter sample, so every run
 * can be replayed exactly.
 */
public final class OrderSagaEngine {

    private final SagaStateMachine machine;
    private final RecoveryPolicy policy;
    private final CompensationPlanner planner;
    private final Duration stepTimeout;
    private final Supplier<UUID> ids;

    public OrderSagaEngine(
            SagaStateMachine machine,
            RecoveryPolicy policy,
            CompensationPlanner planner,
            Duration stepTimeout,
            Supplier<UUID> ids) {
        this.machine = Objects.requireNonNull(machine, "machine");
        this.policy = Objects.requireNonNull(policy, "policy");
        this.planner = Objects.requireNonNull(planner, "planner");
        this.stepTimeout = Objects.requireNonNull(stepTimeout, "stepTimeout");
        this.ids = Objects.requireNonNull(ids, "ids");
        if (!stepTimeout.isPositive()) {
            throw new IllegalArgumentException("stepTimeout must be positive");
        }
    }

    /** Creates the Saga and enqueues the first command. */
    public SagaInstance start(UUID sagaId, UUID correlationId, OrderSagaData data, Instant now) {
        List<StepExecution> steps = OrderSagaDefinition.steps().stream()
                .map(d -> StepExecution.pending(ids.get(), d.name(), OrderSagaDefinition.order(d.name())))
                .toList();
        SagaInstance saga =
                SagaInstance.start(sagaId, correlationId, data, policy.mode().name(), steps, now);
        machine.moveSaga(saga, SagaStatus.RUNNING, "first command enqueued", now);
        sendForward(saga, saga.step(OrderSagaDefinition.steps().getFirst().name()), "first attempt", now);
        updateWakeup(saga);
        return saga;
    }

    /** Applies one participant reply, or reports it as stale without changing anything. */
    public ReplyOutcome onReply(SagaInstance saga, MessageEnvelope reply, Instant now, double jitter) {
        if (saga.status().isTerminal()) {
            return ReplyOutcome.stale("saga is already " + saga.status());
        }
        StepExecution step = saga.step(reply.stepName());
        ReplyOutcome outcome;
        if (reply.idempotencyKey().equals(IdempotencyKey.of(saga.id(), step.name(), StepAction.EXECUTE))) {
            outcome = onForwardReply(saga, step, reply, now, jitter);
        } else if (reply.idempotencyKey().equals(IdempotencyKey.of(saga.id(), step.name(), StepAction.COMPENSATE))) {
            outcome = onCompensationReply(saga, step, reply, now, jitter);
        } else {
            outcome = ReplyOutcome.stale("idempotency key does not belong to step " + step.name());
        }
        updateWakeup(saga);
        return outcome;
    }

    /** Sends due retries and handles expired timeouts. Safe to call at any time; does nothing if nothing is due. */
    public void onWakeup(SagaInstance saga, Instant now, double jitter) {
        if (saga.status().isTerminal()) {
            saga.setNextWakeupAt(null);
            return;
        }
        for (StepExecution step : saga.steps()) {
            if (step.status() == StepStatus.RETRY_SCHEDULED
                    && !step.nextAttemptAt().isAfter(now)) {
                if (saga.status() == SagaStatus.WAITING_FOR_RETRY) {
                    machine.moveSaga(saga, SagaStatus.RUNNING, "retry of " + step.name() + " due", now);
                }
                sendForward(saga, step, "retry " + step.attemptCount() + " due", now);
            } else if (step.status() == StepStatus.IN_PROGRESS && isExpired(step.inProgressAt(), now)) {
                onForwardFailure(saga, step, Failure.timeout(), now, jitter);
            }
        }
        for (CompensationExecution comp : saga.compensations()) {
            if (comp.status() != CompensationStatus.PENDING) {
                continue;
            }
            if (comp.nextAttemptAt() != null && !comp.nextAttemptAt().isAfter(now)) {
                sendCompensation(saga, comp, now);
            } else if (comp.awaitsReply() && isExpired(comp.inProgressAt(), now)) {
                onCompensationFailure(saga, saga.step(comp.stepName()), comp, Failure.timeout(), now, jitter);
            }
        }
        updateWakeup(saga);
    }

    /**
     * The broker confirmed a command. Starts the step's timeout clock if the command is still the step's
     * latest one (ADR-0007 §4).
     *
     * @return whether anything changed
     */
    public boolean onCommandPublished(SagaInstance saga, UUID messageId, Instant at) {
        if (saga.status().isTerminal()) {
            return false;
        }
        for (StepExecution step : saga.steps()) {
            if (messageId.equals(step.commandMessageId()) && step.status() == StepStatus.COMMAND_PUBLISHED) {
                machine.moveStep(saga, step, StepStatus.IN_PROGRESS, "broker confirmed the command", at);
                step.recordInProgress(at);
                updateWakeup(saga);
                return true;
            }
        }
        for (CompensationExecution comp : saga.compensations()) {
            if (messageId.equals(comp.commandMessageId()) && comp.awaitsReply() && comp.inProgressAt() == null) {
                comp.recordInProgress(at);
                saga.touch(at);
                updateWakeup(saga);
                return true;
            }
        }
        return false;
    }

    private ReplyOutcome onForwardReply(
            SagaInstance saga, StepExecution step, MessageEnvelope reply, Instant now, double jitter) {
        if (!step.status().awaitsReply()) {
            return ReplyOutcome.stale("step " + step.name() + " is " + step.status() + ", not awaiting a reply");
        }
        StepDefinition definition = OrderSagaDefinition.step(step.name());
        Optional<Failure> failure;
        if (reply.type() == definition.success()) {
            failure = Optional.empty();
        } else if (reply.type() == definition.rejection() || reply.type() == MessageType.OPERATION_FAILED) {
            failure = Optional.of(toFailure(reply));
        } else {
            return ReplyOutcome.stale("reply " + reply.type() + " does not belong to step " + step.name());
        }
        if (failure.isPresent() && !reply.causationId().equals(step.commandMessageId())) {
            return supersededFailure(step.name(), reply);
        }
        if (step.status() == StepStatus.COMMAND_PUBLISHED) {
            machine.moveStep(saga, step, StepStatus.IN_PROGRESS, "reply arrived before the publish confirm", now);
            step.recordInProgress(now);
        }
        if (failure.isPresent()) {
            onForwardFailure(saga, step, failure.get(), now, jitter);
            return ReplyOutcome.applied(reply.type() + " for " + step.name());
        }
        machine.moveStep(saga, step, StepStatus.SUCCEEDED, reply.type().name(), now);
        step.recordFinished(now);
        Optional<StepDefinition> next = OrderSagaDefinition.next(step.name());
        if (next.isPresent()) {
            sendForward(saga, saga.step(next.get().name()), "first attempt", now);
        } else {
            complete(saga, now);
        }
        return ReplyOutcome.applied(reply.type() + " for " + step.name());
    }

    private void complete(SagaInstance saga, Instant now) {
        // Invariant 1: COMPLETED only if every required step SUCCEEDED.
        if (saga.steps().stream().anyMatch(s -> s.status() != StepStatus.SUCCEEDED)) {
            throw new IllegalStateException("saga " + saga.id() + " cannot complete with unfinished steps");
        }
        machine.moveSaga(saga, SagaStatus.COMPLETED, "all required steps SUCCEEDED", now);
    }

    private void onForwardFailure(SagaInstance saga, StepExecution step, Failure failure, Instant now, double jitter) {
        step.recordFailure(failure.kind().name(), failure.errorCode());
        StepContext context = new StepContext(
                step.name(), StepAction.EXECUTE, step.attemptCount(), step.firstAttemptAt(), now, jitter);
        RecoveryDecision decision = policy.decide(failure, context);
        record(saga, context, decision, now);
        switch (decision.action()) {
            case RETRY, DEFER -> {
                machine.moveStep(saga, step, StepStatus.RETRY_SCHEDULED, decision.reason(), now);
                step.scheduleRetry(now.plus(decision.delay()));
                machine.moveSaga(saga, SagaStatus.WAITING_FOR_RETRY, "retry of " + step.name() + " scheduled", now);
            }
            case COMPENSATE -> {
                machine.moveStep(saga, step, StepStatus.FAILED, decision.reason(), now);
                step.recordFinished(now);
                startCompensation(saga, step.name() + " failed: " + failure.errorCode(), now);
            }
            case ESCALATE -> {
                machine.moveStep(saga, step, StepStatus.FAILED, decision.reason(), now);
                step.recordFinished(now);
                escalate(saga, step, decision.reason(), now);
            }
            case VERIFY_OUTCOME, IGNORE_DUPLICATE ->
                throw new IllegalStateException(decision.action() + " is not supported before M6");
        }
    }

    private void startCompensation(SagaInstance saga, String cause, Instant now) {
        List<StepExecution> toCompensate = planner.stepsToCompensate(saga);
        if (toCompensate.isEmpty()) {
            machine.moveSaga(saga, SagaStatus.FAILED_UNRECOVERABLE, "nothing to compensate; " + cause, now);
            return;
        }
        if (!planner.allCompensable(toCompensate)) {
            StepExecution first = toCompensate.getFirst();
            escalate(saga, first, "a succeeded step has no compensation; " + cause, now);
            return;
        }
        machine.moveSaga(saga, SagaStatus.COMPENSATING, cause, now);
        for (StepExecution step : toCompensate) {
            machine.moveStep(saga, step, StepStatus.COMPENSATION_PENDING, "saga compensating", now);
            saga.addCompensation(CompensationExecution.pending(ids.get(), step.name()));
        }
        sendCompensation(saga, planner.next(saga).orElseThrow(), now);
    }

    private ReplyOutcome onCompensationReply(
            SagaInstance saga, StepExecution step, MessageEnvelope reply, Instant now, double jitter) {
        Optional<CompensationExecution> found = saga.compensation(step.name());
        if (found.isEmpty() || !found.get().awaitsReply()) {
            return ReplyOutcome.stale("no compensation of " + step.name() + " is awaiting a reply");
        }
        CompensationExecution comp = found.get();
        CompensationDefinition definition =
                OrderSagaDefinition.step(step.name()).compensationDefinition().orElseThrow();
        if (reply.type() == definition.success()) {
            comp.markCompensated(now);
            machine.moveStep(saga, step, StepStatus.COMPENSATED, reply.type().name(), now);
            Optional<CompensationExecution> next = planner.next(saga);
            if (next.isPresent()) {
                sendCompensation(saga, next.get(), now);
            } else if (planner.allCompensated(saga)) {
                // Invariant 5: FAILED_COMPENSATED only when every required compensation succeeded.
                machine.moveSaga(saga, SagaStatus.FAILED_COMPENSATED, "every required compensation COMPENSATED", now);
            }
        } else if (reply.type() == MessageType.OPERATION_FAILED) {
            if (!reply.causationId().equals(comp.commandMessageId())) {
                return supersededFailure(step.name(), reply);
            }
            onCompensationFailure(saga, step, comp, toFailure(reply), now, jitter);
        } else {
            return ReplyOutcome.stale("reply " + reply.type() + " does not compensate " + step.name());
        }
        return ReplyOutcome.applied(reply.type() + " for compensation of " + step.name());
    }

    private void onCompensationFailure(
            SagaInstance saga,
            StepExecution step,
            CompensationExecution comp,
            Failure failure,
            Instant now,
            double jitter) {
        StepContext context = new StepContext(
                step.name(), StepAction.COMPENSATE, comp.attemptCount(), comp.firstAttemptAt(), now, jitter);
        RecoveryDecision decision = policy.decide(failure, context);
        record(saga, context, decision, now);
        switch (decision.action()) {
            case RETRY, DEFER -> {
                comp.recordFailure(failure.errorCode(), now.plus(decision.delay()));
                machine.moveStep(saga, step, StepStatus.COMPENSATION_PENDING, decision.reason(), now);
            }
            case ESCALATE, COMPENSATE -> {
                // A compensation cannot itself be compensated; giving up means a person must look (ADR-0003).
                comp.markFailed(failure.errorCode(), now);
                machine.moveStep(saga, step, StepStatus.COMPENSATION_FAILED, decision.reason(), now);
                escalate(saga, step, decision.reason(), now);
            }
            case VERIFY_OUTCOME, IGNORE_DUPLICATE ->
                throw new IllegalStateException(decision.action() + " is not supported before M6");
        }
    }

    /**
     * A failure answers an earlier attempt than the outstanding one (ADR-0008). It says nothing about the
     * newer attempt, so it must not use up that attempt's budget. A success, in contrast, is applied whichever
     * attempt it answers: every attempt shares one idempotency key, so the operation committed exactly once.
     */
    private static ReplyOutcome supersededFailure(StepName step, MessageEnvelope reply) {
        return ReplyOutcome.stale(reply.type() + " for " + step + " answers superseded attempt " + reply.causationId());
    }

    private void escalate(SagaInstance saga, StepExecution step, String reason, Instant now) {
        machine.moveSaga(saga, SagaStatus.MANUAL_INTERVENTION_REQUIRED, reason, now);
        saga.openManualIntervention(new ManualInterventionCase(ids.get(), step.name(), reason, now));
    }

    private void sendForward(SagaInstance saga, StepExecution step, String reason, Instant now) {
        StepDefinition definition = OrderSagaDefinition.step(step.name());
        UUID messageId = ids.get();
        machine.moveStep(saga, step, StepStatus.COMMAND_PUBLISHED, reason, now);
        step.recordCommandSent(messageId, now);
        saga.send(new OutgoingCommand(
                messageId,
                step.id(),
                step.name(),
                StepAction.EXECUTE,
                IdempotencyKey.of(saga.id(), step.name(), StepAction.EXECUTE),
                definition.participant(),
                definition.command().apply(saga.data())));
    }

    private void sendCompensation(SagaInstance saga, CompensationExecution comp, Instant now) {
        StepDefinition definition = OrderSagaDefinition.step(comp.stepName());
        CompensationDefinition compensation =
                definition.compensationDefinition().orElseThrow();
        UUID messageId = ids.get();
        comp.recordCommandSent(messageId, now);
        saga.touch(now);
        saga.send(new OutgoingCommand(
                messageId,
                comp.id(),
                comp.stepName(),
                StepAction.COMPENSATE,
                IdempotencyKey.of(saga.id(), comp.stepName(), StepAction.COMPENSATE),
                definition.participant(),
                compensation.command().apply(saga.data())));
    }

    private void record(SagaInstance saga, StepContext context, RecoveryDecision decision, Instant now) {
        saga.recordDecision(new RecoveryDecisionRecord(
                ids.get(),
                context.stepName(),
                context.action(),
                decision.failureClass(),
                decision.action().name(),
                context.attemptsSoFar(),
                decision.action() == RecoveryAction.RETRY || decision.action() == RecoveryAction.DEFER
                        ? decision.delay()
                        : null,
                policy.mode().name(),
                decision.policyVersion(),
                decision.reason(),
                now));
    }

    private boolean isExpired(Instant since, Instant now) {
        return since != null && !since.plus(stepTimeout).isAfter(now);
    }

    /** The earliest moment the scheduler must look at this Saga again, or {@code null} if never. */
    private void updateWakeup(SagaInstance saga) {
        if (saga.status().isTerminal()) {
            saga.setNextWakeupAt(null);
            return;
        }
        Stream<Instant> stepTimes = saga.steps().stream().map(s -> switch (s.status()) {
            case RETRY_SCHEDULED -> s.nextAttemptAt();
            case IN_PROGRESS ->
                s.inProgressAt() == null ? null : s.inProgressAt().plus(stepTimeout);
            default -> null;
        });
        Stream<Instant> compTimes = saga.compensations().stream()
                .filter(c -> c.status() == CompensationStatus.PENDING)
                .map(c -> c.nextAttemptAt() != null
                        ? c.nextAttemptAt()
                        : c.inProgressAt() != null ? c.inProgressAt().plus(stepTimeout) : null);
        saga.setNextWakeupAt(Stream.concat(stepTimes, compTimes)
                .filter(Objects::nonNull)
                .min(Comparator.naturalOrder())
                .orElse(null));
    }

    private static Failure toFailure(MessageEnvelope reply) {
        return switch (reply.payload()) {
            case OperationFailed f ->
                new Failure(FailureKind.OPERATION_FAILED, f.errorCode(), f.retryable(), f.detail());
            case OrderRejected r -> rejected(r.reasonCode());
            case InventoryRejected r -> rejected(r.reasonCode());
            case PaymentDeclined r -> rejected(r.reasonCode());
            default -> throw new IllegalArgumentException("not a failure reply: " + reply.type());
        };
    }

    private static Failure rejected(String reasonCode) {
        return new Failure(FailureKind.REJECTED, reasonCode, false, "rejected by a business rule");
    }
}
