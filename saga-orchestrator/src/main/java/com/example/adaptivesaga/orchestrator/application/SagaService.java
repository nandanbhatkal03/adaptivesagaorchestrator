package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaData;
import com.example.adaptivesaga.orchestrator.domain.OutgoingCommand;
import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.state.IllegalTransitionException;
import java.time.Clock;
import java.time.Instant;
import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Transactional shell around {@link OrderSagaEngine}. Each use case is one local transaction that loads the
 * Saga, lets the engine decide, and writes state, audit rows and outbox commands together (build prompt
 * §5.4). Optimistic-lock conflicts are retried by reloading.
 */
@Service
public class SagaService {

    private static final Logger log = LoggerFactory.getLogger(SagaService.class);
    private static final int MAX_CONFLICT_RETRIES = 3;

    private final OrderSagaEngine engine;
    private final SagaRepository sagas;
    private final CommandPublisher outbox;
    private final ReplyInbox inbox;
    private final TransactionTemplate tx;
    private final Clock clock;
    private final JitterSource jitter;

    public SagaService(
            OrderSagaEngine engine,
            SagaRepository sagas,
            CommandPublisher outbox,
            ReplyInbox inbox,
            TransactionTemplate tx,
            Clock clock,
            JitterSource jitter) {
        this.engine = engine;
        this.sagas = sagas;
        this.outbox = outbox;
        this.inbox = inbox;
        this.tx = tx;
        this.clock = clock;
        this.jitter = jitter;
    }

    public StartedSaga start(StartOrderSaga request) {
        UUID sagaId = UUID.randomUUID();
        UUID orderId = UUID.randomUUID();
        OrderSagaData data = new OrderSagaData(orderId, request.customerId(), request.lines(), request.total());
        return tx.execute(status -> {
            SagaInstance saga = engine.start(sagaId, UUID.randomUUID(), data, clock.instant());
            write(saga);
            log.info("saga {} started for order {}", sagaId, orderId);
            return new StartedSaga(sagaId, orderId, saga.status());
        });
    }

    /** Applies one reply exactly once per message ID; stale replies are recorded and otherwise ignored. */
    public ReplyOutcome handleReply(MessageEnvelope reply) {
        try {
            return withConflictRetry(() -> tx.execute(status -> {
                if (!inbox.recordApplied(reply)) {
                    return ReplyOutcome.stale("duplicate delivery of message " + reply.messageId());
                }
                Optional<SagaInstance> found = sagas.load(reply.sagaId());
                if (found.isEmpty()) {
                    inbox.recordStale(reply);
                    return ReplyOutcome.stale("unknown saga");
                }
                SagaInstance saga = found.get();
                ReplyOutcome outcome = engine.onReply(saga, reply, clock.instant(), jitter.next());
                if (outcome.applied()) {
                    write(saga);
                } else {
                    inbox.recordStale(reply);
                }
                return outcome;
            }));
        } catch (IllegalTransitionException e) {
            // The whole unit of work rolled back; keep a record so a redelivery is not tried again.
            tx.executeWithoutResult(status -> inbox.recordStale(reply));
            return ReplyOutcome.stale(e.getMessage());
        }
    }

    /**
     * Processes up to {@code max} Sagas whose retry or timeout is due, each at most once and in its own
     * transaction. A Saga that fails is logged and skipped until the next pass, so it cannot block the others.
     *
     * @return how many Sagas were processed
     */
    public int wakeUpDueSagas(int max) {
        Set<UUID> seen = new HashSet<>();
        int processed = 0;
        while (seen.size() < max) {
            AtomicReference<UUID> claimed = new AtomicReference<>();
            try {
                if (!withConflictRetry(() -> tx.execute(status -> wakeUpNextDue(seen, claimed)))) {
                    break;
                }
                processed++;
            } catch (RuntimeException e) {
                if (claimed.get() == null) {
                    throw e; // the claim itself failed, e.g. the database is down
                }
                log.error("wake-up of saga {} failed; it is retried on the next pass", claimed.get(), e);
            }
            seen.add(claimed.get());
        }
        return processed;
    }

    private boolean wakeUpNextDue(Set<UUID> seen, AtomicReference<UUID> claimed) {
        claimed.set(null);
        Instant now = clock.instant();
        Optional<UUID> due = sagas.claimNextDue(now, seen);
        if (due.isEmpty()) {
            return false;
        }
        claimed.set(due.get());
        SagaInstance saga = sagas.load(due.get()).orElseThrow();
        engine.onWakeup(saga, now, jitter.next());
        write(saga);
        return true;
    }

    /** The relay saw the broker confirm {@code messageId}; starts the step's timeout clock (ADR-0007 §4). */
    public void commandPublished(UUID sagaId, UUID messageId, Instant at) {
        withConflictRetry(() -> tx.execute(status -> {
            sagas.load(sagaId).ifPresent(saga -> {
                if (engine.onCommandPublished(saga, messageId, at)) {
                    write(saga);
                }
            });
            return null;
        }));
    }

    private void write(SagaInstance saga) {
        for (OutgoingCommand command : saga.pendingCommands()) {
            outbox.enqueue(new MessageEnvelope(
                    command.messageId(),
                    saga.id(),
                    command.stepId(),
                    command.stepName(),
                    saga.correlationId(),
                    null, // commands have no causation in schema v2 (ADR-0008)
                    command.idempotencyKey(),
                    MessageType.forPayload(command.command()),
                    MessageEnvelope.CURRENT_SCHEMA_VERSION,
                    clock.instant(),
                    command.command()));
        }
        sagas.save(saga);
    }

    private static <T> T withConflictRetry(Supplier<T> work) {
        for (int attempt = 1; ; attempt++) {
            try {
                return work.get();
            } catch (OptimisticLockingFailureException e) {
                if (attempt >= MAX_CONFLICT_RETRIES) {
                    throw e;
                }
                log.debug("optimistic lock conflict, retrying (attempt {})", attempt);
            }
        }
    }
}
