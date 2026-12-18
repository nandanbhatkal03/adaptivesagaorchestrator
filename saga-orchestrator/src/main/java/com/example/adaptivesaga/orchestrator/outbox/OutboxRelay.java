package com.example.adaptivesaga.orchestrator.outbox;

import com.example.adaptivesaga.orchestrator.application.SagaService;
import com.example.adaptivesaga.orchestrator.messaging.ConfirmingPublisher;
import com.example.adaptivesaga.orchestrator.messaging.OutboundMessage;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes unpublished outbox rows oldest-first in bounded batches, locked with {@code FOR UPDATE SKIP
 * LOCKED} so several instances can run. {@code published_at} is set only after the broker confirmed; a
 * failed publish leaves the rows for the next poll (ADR-0005 §3). Confirmed commands are then reported to
 * the Saga so it starts the step timeout (ADR-0007 §4).
 */
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private record Confirmed(UUID sagaId, UUID messageId) {}

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ConfirmingPublisher publisher;
    private final SagaService sagas;
    private final Clock clock;
    private final int batchSize;
    private final Duration confirmTimeout;

    public OutboxRelay(
            JdbcClient jdbc,
            TransactionTemplate tx,
            ConfirmingPublisher publisher,
            SagaService sagas,
            Clock clock,
            int batchSize,
            Duration confirmTimeout) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.publisher = publisher;
        this.sagas = sagas;
        this.clock = clock;
        this.batchSize = batchSize;
        this.confirmTimeout = confirmTimeout;
    }

    /** One relay pass. Exceptions are logged, never propagated, so the schedule keeps running. */
    public void relayOnce() {
        List<Confirmed> confirmed;
        Instant publishedAt;
        try {
            publishedAt = clock.instant();
            confirmed = tx.execute(status -> publishBatch(publishedAt));
        } catch (RuntimeException e) {
            log.warn("outbox relay pass failed; rows stay unpublished: {}", e.getMessage());
            return;
        }
        for (Confirmed c : confirmed) {
            try {
                sagas.commandPublished(c.sagaId(), c.messageId(), publishedAt);
            } catch (RuntimeException e) {
                log.warn("could not record publish of {} for saga {}: {}", c.messageId(), c.sagaId(), e.getMessage());
            }
        }
    }

    private List<Confirmed> publishBatch(Instant publishedAt) {
        List<OutboundMessage> batch = jdbc.sql("""
                        select message_id, saga_id, message_type, exchange, routing_key, envelope::text as body,
                            (envelope->>'correlationId')::uuid as correlation_id
                        from orchestrator_outbox
                        where published_at is null
                        order by created_at
                        limit :limit
                        for update skip locked""")
                .param("limit", batchSize)
                .query((rs, n) -> new OutboundMessage(
                        rs.getObject("message_id", UUID.class),
                        rs.getObject("saga_id", UUID.class),
                        rs.getObject("correlation_id", UUID.class),
                        rs.getString("message_type"),
                        rs.getString("exchange"),
                        rs.getString("routing_key"),
                        rs.getString("body").getBytes(StandardCharsets.UTF_8)))
                .list();
        if (batch.isEmpty()) {
            return List.of();
        }
        Set<UUID> ok = publisher.publish(batch, confirmTimeout);
        if (!ok.isEmpty()) {
            jdbc.sql("update orchestrator_outbox set published_at = :at where message_id in (:ids)")
                    .param("at", Timestamp.from(publishedAt))
                    .param("ids", ok)
                    .update();
        }
        return batch.stream()
                .filter(m -> ok.contains(m.messageId()))
                .map(m -> new Confirmed(m.sagaId(), m.messageId()))
                .toList();
    }
}
