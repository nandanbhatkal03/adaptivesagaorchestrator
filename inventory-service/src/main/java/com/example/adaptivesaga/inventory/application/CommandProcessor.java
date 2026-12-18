package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.Payload;
import java.time.Clock;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Handles one command in one local transaction (build prompt §5.3, ADR-0005 §2): inbox row → recorded
 * result or business change → idempotency record → reply in the outbox. If two deliveries of the same
 * operation race, the primary key on {@code idempotency_record} makes one transaction fail; its message is
 * redelivered and then replays the recorded result.
 */
@Service
public class CommandProcessor {

    private final InboxStore inbox;
    private final IdempotencyStore idempotency;
    private final ReplyOutbox outbox;
    private final CommandHandler handler;
    private final Clock clock;

    public CommandProcessor(
            InboxStore inbox, IdempotencyStore idempotency, ReplyOutbox outbox, CommandHandler handler, Clock clock) {
        this.inbox = inbox;
        this.idempotency = idempotency;
        this.outbox = outbox;
        this.handler = handler;
        this.clock = clock;
    }

    @Transactional
    public ProcessingOutcome process(MessageEnvelope command) {
        if (!inbox.firstDelivery(command)) {
            return ProcessingOutcome.DUPLICATE;
        }
        Optional<Payload> recorded = idempotency.recordedReply(command.idempotencyKey());
        if (recorded.isPresent()) {
            outbox.enqueue(command.replyWith(clock.instant(), recorded.get()));
            return ProcessingOutcome.REPLAYED;
        }
        CommandResult result = handler.handle(command);
        if (!(result instanceof CommandResult.Failed)) {
            idempotency.record(command, result);
        }
        outbox.enqueue(command.replyWith(clock.instant(), result.reply()));
        return ProcessingOutcome.EXECUTED;
    }
}
