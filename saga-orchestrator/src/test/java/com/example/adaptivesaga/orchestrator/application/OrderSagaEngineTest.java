package com.example.adaptivesaga.orchestrator.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.InventoryReleased;
import com.example.adaptivesaga.contracts.event.InventoryReserved;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.OrderApproved;
import com.example.adaptivesaga.contracts.event.OrderCancelled;
import com.example.adaptivesaga.contracts.event.OrderCreated;
import com.example.adaptivesaga.contracts.event.OrderRejected;
import com.example.adaptivesaga.contracts.event.PaymentAuthorized;
import com.example.adaptivesaga.contracts.event.PaymentDeclined;
import com.example.adaptivesaga.orchestrator.compensation.CompensationPlanner;
import com.example.adaptivesaga.orchestrator.domain.CompensationStatus;
import com.example.adaptivesaga.orchestrator.domain.ManualInterventionCase;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaData;
import com.example.adaptivesaga.orchestrator.domain.OutgoingCommand;
import com.example.adaptivesaga.orchestrator.domain.RecoveryDecisionRecord;
import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.SagaTransition;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import com.example.adaptivesaga.orchestrator.recoverypolicy.FixedRecoveryPolicy;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RetrySettings;
import com.example.adaptivesaga.orchestrator.state.IllegalTransitionException;
import com.example.adaptivesaga.orchestrator.state.SagaStateMachine;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Scenario tests of the B0 engine without Spring or I/O: T01, T02, T04, timeouts, compensation failure, T11. */
class OrderSagaEngineTest {

    private static final RetrySettings BUDGET = new RetrySettings(
            3, Duration.ofSeconds(30), Duration.ofMillis(200), Duration.ofSeconds(2), Duration.ZERO, "B0-test");
    private static final Duration TIMEOUT = Duration.ofSeconds(10);

    private final OrderSagaEngine engine = new OrderSagaEngine(
            new SagaStateMachine(),
            new FixedRecoveryPolicy(BUDGET),
            new CompensationPlanner(),
            TIMEOUT,
            UUID::randomUUID);

    private Instant now = Instant.parse("2026-12-18T10:00:00Z");
    private SagaInstance saga;
    private final List<OutgoingCommand> sent = new ArrayList<>();
    private final List<SagaTransition> transitions = new ArrayList<>();
    private final List<RecoveryDecisionRecord> decisions = new ArrayList<>();
    private final List<ManualInterventionCase> cases = new ArrayList<>();

    @BeforeEach
    void start() {
        OrderSagaData data = new OrderSagaData(
                UUID.randomUUID(),
                "c-1",
                List.of(new OrderLine("SKU-1", 2)),
                new Money(new BigDecimal("59.90"), "EUR"));
        saga = engine.start(UUID.randomUUID(), UUID.randomUUID(), data, now);
        drain();
    }

    @Test
    void startEnqueuesCreateOrderAndRunsTheSaga() {
        assertThat(saga.status()).isEqualTo(SagaStatus.RUNNING);
        assertThat(sent).singleElement().satisfies(c -> {
            assertThat(c.stepName()).isEqualTo(StepName.CREATE_ORDER);
            assertThat(c.action()).isEqualTo(StepAction.EXECUTE);
            assertThat(c.idempotencyKey().value()).isEqualTo(saga.id() + ":CREATE_ORDER:EXECUTE");
        });
        assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.COMMAND_PUBLISHED);
    }

    @Test
    void t01HappyPathCompletesWithEveryStepSucceeded() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        succeed(StepName.RESERVE_INVENTORY, new InventoryReserved(orderId(), UUID.randomUUID()));
        succeed(StepName.AUTHORIZE_PAYMENT, new PaymentAuthorized(orderId(), UUID.randomUUID()));
        succeed(StepName.APPROVE_ORDER, new OrderApproved(orderId()));

        assertThat(saga.status()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(saga.steps()).allMatch(s -> s.status() == StepStatus.SUCCEEDED && s.attemptCount() == 1);
        assertThat(saga.nextWakeupAt()).isNull();
        assertThat(sent)
                .extracting(OutgoingCommand::stepName)
                .containsExactly(
                        StepName.CREATE_ORDER,
                        StepName.RESERVE_INVENTORY,
                        StepName.AUTHORIZE_PAYMENT,
                        StepName.APPROVE_ORDER);
        assertThat(transitions)
                .filteredOn(t -> t.stepName() == null)
                .extracting(SagaTransition::to)
                .containsExactly("STARTED", "RUNNING", "COMPLETED");
    }

    @Test
    void publishConfirmStartsTheTimeoutClockOnlyForTheLatestCommand() {
        OutgoingCommand create = sent.getFirst();
        assertThat(engine.onCommandPublished(saga, UUID.randomUUID(), now)).isFalse();
        assertThat(engine.onCommandPublished(saga, create.messageId(), now)).isTrue();

        assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.IN_PROGRESS);
        assertThat(saga.nextWakeupAt()).isEqualTo(now.plus(TIMEOUT));
        assertThat(engine.onCommandPublished(saga, create.messageId(), now)).isFalse();
    }

    @Test
    void t02TransientFailureIsRetriedWithTheSameKeyAndThenSucceeds() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        succeed(StepName.RESERVE_INVENTORY, new InventoryReserved(orderId(), UUID.randomUUID()));

        reply(StepName.AUTHORIZE_PAYMENT, StepAction.EXECUTE, new OperationFailed("SIMULATED", "flaky", true));
        assertThat(saga.status()).isEqualTo(SagaStatus.WAITING_FOR_RETRY);
        assertThat(saga.step(StepName.AUTHORIZE_PAYMENT).status()).isEqualTo(StepStatus.RETRY_SCHEDULED);
        assertThat(saga.nextWakeupAt()).isEqualTo(now.plusMillis(200));
        assertThat(decisions).singleElement().satisfies(d -> {
            assertThat(d.selectedAction()).isEqualTo("RETRY");
            assertThat(d.failureClass()).isEqualTo("OPERATION_FAILED");
            assertThat(d.policyVersion()).isEqualTo("B0-test");
        });
        sent.clear();

        engine.onWakeup(saga, now.plusMillis(199), 0.0);
        drain();
        assertThat(sent).isEmpty();

        now = now.plusMillis(200);
        engine.onWakeup(saga, now, 0.0);
        drain();
        assertThat(saga.status()).isEqualTo(SagaStatus.RUNNING);
        assertThat(sent).singleElement().satisfies(c -> {
            assertThat(c.stepName()).isEqualTo(StepName.AUTHORIZE_PAYMENT);
            assertThat(c.idempotencyKey().value()).isEqualTo(saga.id() + ":AUTHORIZE_PAYMENT:EXECUTE");
        });
        sent.clear();

        succeed(StepName.AUTHORIZE_PAYMENT, new PaymentAuthorized(orderId(), UUID.randomUUID()));
        succeed(StepName.APPROVE_ORDER, new OrderApproved(orderId()));
        assertThat(saga.status()).isEqualTo(SagaStatus.COMPLETED);
        assertThat(saga.step(StepName.AUTHORIZE_PAYMENT).attemptCount()).isEqualTo(2);
    }

    @Test
    void t04InventoryRejectionIsRetriedThenOrderIsCancelled() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        rejectUntilBudgetIsUsed(StepName.RESERVE_INVENTORY, new InventoryRejected(orderId(), "INSUFFICIENT_STOCK"));

        assertThat(saga.status()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(saga.step(StepName.RESERVE_INVENTORY).status()).isEqualTo(StepStatus.FAILED);
        assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.COMPENSATION_PENDING);
        assertThat(sent).singleElement().satisfies(c -> {
            assertThat(c.action()).isEqualTo(StepAction.COMPENSATE);
            assertThat(c.command()).isInstanceOf(CancelOrderCommand.class);
            assertThat(c.idempotencyKey().value()).isEqualTo(saga.id() + ":CREATE_ORDER:COMPENSATE");
        });
        sent.clear();

        reply(StepName.CREATE_ORDER, StepAction.COMPENSATE, new OrderCancelled(orderId()));
        assertThat(saga.status()).isEqualTo(SagaStatus.FAILED_COMPENSATED);
        assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.COMPENSATED);
        assertThat(saga.step(StepName.AUTHORIZE_PAYMENT).status()).isEqualTo(StepStatus.PENDING);
    }

    @Test
    void t04PaymentDeclineCompensatesInReverseOrder() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        succeed(StepName.RESERVE_INVENTORY, new InventoryReserved(orderId(), UUID.randomUUID()));
        rejectUntilBudgetIsUsed(StepName.AUTHORIZE_PAYMENT, new PaymentDeclined(orderId(), "LIMIT_EXCEEDED"));

        assertThat(sent)
                .singleElement()
                .extracting(OutgoingCommand::command)
                .isInstanceOf(ReleaseInventoryCommand.class);
        sent.clear();
        reply(StepName.RESERVE_INVENTORY, StepAction.COMPENSATE, new InventoryReleased(orderId()));
        assertThat(saga.status()).isEqualTo(SagaStatus.COMPENSATING);
        assertThat(sent).singleElement().extracting(OutgoingCommand::command).isInstanceOf(CancelOrderCommand.class);
        sent.clear();
        reply(StepName.CREATE_ORDER, StepAction.COMPENSATE, new OrderCancelled(orderId()));

        assertThat(saga.status()).isEqualTo(SagaStatus.FAILED_COMPENSATED);
        assertThat(saga.compensations()).allMatch(c -> c.status() == CompensationStatus.COMPENSATED);
    }

    @Test
    void rejectionOfTheFirstStepEndsUnrecoverableBecauseNothingSucceeded() {
        rejectUntilBudgetIsUsed(StepName.CREATE_ORDER, new OrderRejected(orderId(), "DUPLICATE_ORDER"));

        assertThat(saga.status()).isEqualTo(SagaStatus.FAILED_UNRECOVERABLE);
        assertThat(saga.compensations()).isEmpty();
        assertThat(sent).isEmpty();
    }

    @Test
    void timeoutIsTreatedAsAFailureAndTheTimedOutStepIsNotCompensated() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        for (int attempt = 1; attempt <= BUDGET.maxAttempts(); attempt++) {
            OutgoingCommand reserve = sent.getLast();
            sent.clear();
            engine.onCommandPublished(saga, reserve.messageId(), now);
            now = now.plus(TIMEOUT);
            engine.onWakeup(saga, now, 0.0);
            drain();
            if (attempt < BUDGET.maxAttempts()) {
                now = saga.step(StepName.RESERVE_INVENTORY).nextAttemptAt();
                engine.onWakeup(saga, now, 0.0);
                drain();
            }
        }

        assertThat(saga.step(StepName.RESERVE_INVENTORY).status()).isEqualTo(StepStatus.FAILED);
        assertThat(saga.step(StepName.RESERVE_INVENTORY).lastErrorClass()).isEqualTo("TIMEOUT");
        assertThat(saga.compensations()).extracting(c -> c.stepName()).containsExactly(StepName.CREATE_ORDER);
        assertThat(saga.status()).isEqualTo(SagaStatus.COMPENSATING);
    }

    @Test
    void earlyReplyBeforeThePublishConfirmIsAccepted() {
        ReplyOutcome outcome = reply(StepName.CREATE_ORDER, StepAction.EXECUTE, new OrderCreated(orderId()));

        assertThat(outcome.applied()).isTrue();
        assertThat(transitions)
                .filteredOn(t -> t.stepName() == StepName.CREATE_ORDER)
                .extracting(SagaTransition::to)
                .containsExactly("COMMAND_PUBLISHED", "IN_PROGRESS", "SUCCEEDED");
    }

    /** TD-14: a reply names the attempt it answers, so a late failure cannot end a newer attempt. */
    @Nested
    class SupersededAttempts {

        private UUID firstAttempt;

        @BeforeEach
        void timeOutTheFirstReservationAndSendTheRetry() {
            succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
            firstAttempt = saga.step(StepName.RESERVE_INVENTORY).commandMessageId();
            engine.onCommandPublished(saga, firstAttempt, now);
            now = now.plus(TIMEOUT);
            engine.onWakeup(saga, now, 0.0);
            now = saga.step(StepName.RESERVE_INVENTORY).nextAttemptAt();
            engine.onWakeup(saga, now, 0.0);
            drain();
            assertThat(saga.step(StepName.RESERVE_INVENTORY).attemptCount()).isEqualTo(2);
        }

        @Test
        void aLateFailureOfTheFirstAttemptDoesNotCountAgainstTheRetry() {
            ReplyOutcome outcome = replyTo(
                    firstAttempt,
                    StepName.RESERVE_INVENTORY,
                    StepAction.EXECUTE,
                    new OperationFailed("DB_BUSY", "late", true));

            assertThat(outcome.applied()).isFalse();
            assertThat(outcome.reason()).contains("superseded");
            assertThat(saga.step(StepName.RESERVE_INVENTORY).status()).isEqualTo(StepStatus.COMMAND_PUBLISHED);
            assertThat(decisions)
                    .extracting(RecoveryDecisionRecord::failureClass)
                    .containsExactly("TIMEOUT");
        }

        @Test
        void aLateRejectionOfTheFirstAttemptIsAlsoIgnored() {
            ReplyOutcome outcome = replyTo(
                    firstAttempt,
                    StepName.RESERVE_INVENTORY,
                    StepAction.EXECUTE,
                    new InventoryRejected(orderId(), "INSUFFICIENT_STOCK"));

            assertThat(outcome.applied()).isFalse();
            assertThat(decisions).hasSize(1);
        }

        @Test
        void aLateSuccessOfTheFirstAttemptIsAppliedBecauseTheOperationCommitted() {
            ReplyOutcome outcome = replyTo(
                    firstAttempt,
                    StepName.RESERVE_INVENTORY,
                    StepAction.EXECUTE,
                    new InventoryReserved(orderId(), UUID.randomUUID()));

            assertThat(outcome.applied()).isTrue();
            assertThat(saga.step(StepName.RESERVE_INVENTORY).status()).isEqualTo(StepStatus.SUCCEEDED);
            assertThat(sent.getLast().stepName()).isEqualTo(StepName.AUTHORIZE_PAYMENT);
        }

        @Test
        void aLateFailureOfAnEarlierCompensationAttemptIsIgnored() {
            succeed(StepName.RESERVE_INVENTORY, new InventoryReserved(orderId(), UUID.randomUUID()));
            rejectUntilBudgetIsUsed(StepName.AUTHORIZE_PAYMENT, new PaymentDeclined(orderId(), "LIMIT_EXCEEDED"));
            UUID firstRelease =
                    saga.compensation(StepName.RESERVE_INVENTORY).orElseThrow().commandMessageId();
            engine.onCommandPublished(saga, firstRelease, now);
            now = now.plus(TIMEOUT);
            engine.onWakeup(saga, now, 0.0);
            now = saga.compensation(StepName.RESERVE_INVENTORY).orElseThrow().nextAttemptAt();
            engine.onWakeup(saga, now, 0.0);
            drain();

            ReplyOutcome outcome = replyTo(
                    firstRelease,
                    StepName.RESERVE_INVENTORY,
                    StepAction.COMPENSATE,
                    new OperationFailed("DB_BUSY", "late", true));

            assertThat(outcome.applied()).isFalse();
            assertThat(saga.compensation(StepName.RESERVE_INVENTORY)
                            .orElseThrow()
                            .attemptCount())
                    .isEqualTo(2);
            assertThat(saga.status()).isEqualTo(SagaStatus.COMPENSATING);
        }
    }

    @Nested
    class StaleReplies {

        @Test
        void aRepeatedSuccessReplyIsIgnored() {
            succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
            sent.clear();
            ReplyOutcome again = reply(StepName.CREATE_ORDER, StepAction.EXECUTE, new OrderCreated(orderId()));

            assertThat(again.applied()).isFalse();
            assertThat(sent).isEmpty();
        }

        @Test
        void aReplyOfTheWrongTypeForTheStepIsIgnored() {
            ReplyOutcome outcome = reply(StepName.CREATE_ORDER, StepAction.EXECUTE, new OrderApproved(orderId()));

            assertThat(outcome.applied()).isFalse();
            assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.COMMAND_PUBLISHED);
        }

        @Test
        void aReplyAfterTheSagaEndedIsIgnored() {
            rejectUntilBudgetIsUsed(StepName.CREATE_ORDER, new OrderRejected(orderId(), "X"));
            assertThat(reply(StepName.CREATE_ORDER, StepAction.EXECUTE, new OrderCreated(orderId()))
                            .applied())
                    .isFalse();
        }

        @Test
        void aCompensationReplyWithoutACompensationIsIgnored() {
            ReplyOutcome outcome = reply(StepName.CREATE_ORDER, StepAction.COMPENSATE, new OrderCancelled(orderId()));
            assertThat(outcome.applied()).isFalse();
        }
    }

    @Test
    void exhaustedCompensationRequiresManualInterventionAndIsNeverReportedAsCompensated() {
        succeed(StepName.CREATE_ORDER, new OrderCreated(orderId()));
        succeed(StepName.RESERVE_INVENTORY, new InventoryReserved(orderId(), UUID.randomUUID()));
        rejectUntilBudgetIsUsed(StepName.AUTHORIZE_PAYMENT, new PaymentDeclined(orderId(), "LIMIT_EXCEEDED"));
        sent.clear();

        for (int attempt = 1; attempt <= BUDGET.maxAttempts(); attempt++) {
            reply(StepName.RESERVE_INVENTORY, StepAction.COMPENSATE, new OperationFailed("DB_DOWN", "x", true));
            if (attempt < BUDGET.maxAttempts()) {
                now = saga.compensation(StepName.RESERVE_INVENTORY)
                        .orElseThrow()
                        .nextAttemptAt();
                engine.onWakeup(saga, now, 0.0);
                drain();
                assertThat(sent)
                        .singleElement()
                        .satisfies(c -> assertThat(c.idempotencyKey().value())
                                .isEqualTo(saga.id() + ":RESERVE_INVENTORY:COMPENSATE"));
                sent.clear();
            }
        }

        assertThat(saga.status()).isEqualTo(SagaStatus.MANUAL_INTERVENTION_REQUIRED);
        assertThat(saga.step(StepName.RESERVE_INVENTORY).status()).isEqualTo(StepStatus.COMPENSATION_FAILED);
        assertThat(saga.step(StepName.CREATE_ORDER).status()).isEqualTo(StepStatus.COMPENSATION_PENDING);
        assertThat(cases)
                .singleElement()
                .satisfies(c -> assertThat(c.stepName()).isEqualTo(StepName.RESERVE_INVENTORY));
        assertThat(decisions)
                .last()
                .satisfies(d -> assertThat(d.selectedAction()).isEqualTo("ESCALATE"));
    }

    @Test
    void stateMachineRejectsIllegalMoves() {
        SagaStateMachine machine = new SagaStateMachine();
        assertThatThrownBy(() -> machine.moveSaga(saga, SagaStatus.FAILED_COMPENSATED, "x", now))
                .isInstanceOf(IllegalTransitionException.class);
        assertThat(saga.status()).isEqualTo(SagaStatus.RUNNING);
        assertThatThrownBy(
                        () -> machine.moveStep(saga, saga.step(StepName.APPROVE_ORDER), StepStatus.SUCCEEDED, "x", now))
                .isInstanceOf(IllegalTransitionException.class);
    }

    private void rejectUntilBudgetIsUsed(StepName step, Payload rejection) {
        for (int attempt = 1; attempt <= BUDGET.maxAttempts(); attempt++) {
            sent.clear();
            reply(step, StepAction.EXECUTE, rejection);
            if (attempt < BUDGET.maxAttempts()) {
                now = saga.step(step).nextAttemptAt();
                engine.onWakeup(saga, now, 0.0);
                drain();
            }
        }
    }

    private void succeed(StepName step, Payload payload) {
        assertThat(reply(step, StepAction.EXECUTE, payload).applied()).isTrue();
    }

    /** A reply to the step's latest command (or its compensation's), as a participant would send it. */
    private ReplyOutcome reply(StepName step, StepAction action, Payload payload) {
        UUID latest = action == StepAction.EXECUTE
                ? saga.step(step).commandMessageId()
                : saga.compensation(step).map(c -> c.commandMessageId()).orElse(UUID.randomUUID());
        return replyTo(latest, step, action, payload);
    }

    private ReplyOutcome replyTo(UUID causationId, StepName step, StepAction action, Payload payload) {
        now = now.plusMillis(5);
        MessageEnvelope envelope = new MessageEnvelope(
                UUID.randomUUID(),
                saga.id(),
                UUID.randomUUID(),
                step,
                saga.correlationId(),
                causationId == null ? UUID.randomUUID() : causationId,
                IdempotencyKey.of(saga.id(), step, action),
                MessageType.forPayload(payload),
                MessageEnvelope.CURRENT_SCHEMA_VERSION,
                now,
                payload);
        ReplyOutcome outcome = engine.onReply(saga, envelope, now, 0.0);
        drain();
        return outcome;
    }

    private void drain() {
        sent.addAll(saga.pendingCommands());
        transitions.addAll(saga.pendingTransitions());
        decisions.addAll(saga.pendingDecisions());
        cases.addAll(saga.pendingManualCases());
        saga.clearPending();
    }

    private UUID orderId() {
        return saga.data().orderId();
    }
}
