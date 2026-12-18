package com.example.adaptivesaga.inventory.outbox;

import com.example.adaptivesaga.inventory.messaging.ConfirmingPublisher;
import com.example.adaptivesaga.inventory.messaging.OutboundMessage;
import java.nio.charset.StandardCharsets;
import java.sql.Timestamp;
import java.time.Clock;
import java.time.Duration;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Publishes unpublished outbox rows oldest-first in bounded batches ({@code FOR UPDATE SKIP LOCKED}) and
 * sets {@code published_at} only after the broker confirmed (ADR-0005 §3).
 */
@Component
public class OutboxRelay {

    private static final Logger log = LoggerFactory.getLogger(OutboxRelay.class);

    private final JdbcClient jdbc;
    private final TransactionTemplate tx;
    private final ConfirmingPublisher publisher;
    private final Clock clock;
    private final int batchSize;
    private final Duration confirmTimeout;

    public OutboxRelay(
            JdbcClient jdbc,
            TransactionTemplate tx,
            ConfirmingPublisher publisher,
            Clock clock,
            @Value("${outbox.batch-size:50}") int batchSize,
            @Value("${outbox.confirm-timeout:5s}") Duration confirmTimeout) {
        this.jdbc = jdbc;
        this.tx = tx;
        this.publisher = publisher;
        this.clock = clock;
        this.batchSize = batchSize;
        this.confirmTimeout = confirmTimeout;
    }

    /** One relay pass. Exceptions are logged, never propagated, so the schedule keeps running. */
    public void relayOnce() {
        try {
            tx.executeWithoutResult(status -> publishBatch());
        } catch (RuntimeException e) {
            log.warn("outbox relay pass failed; rows stay unpublished: {}", e.getMessage());
        }
    }

    private void publishBatch() {
        List<OutboundMessage> batch = jdbc.sql("""
                        select message_id, message_type, exchange, routing_key, envelope::text as body,
                            (envelope->>'correlationId')::uuid as correlation_id
                        from outbox_message
                        where published_at is null
                        order by created_at
                        limit :limit
                        for update skip locked""")
                .param("limit", batchSize)
                .query((rs, n) -> new OutboundMessage(
                        rs.getObject("message_id", UUID.class),
                        rs.getObject("correlation_id", UUID.class),
                        rs.getString("message_type"),
                        rs.getString("exchange"),
                        rs.getString("routing_key"),
                        rs.getString("body").getBytes(StandardCharsets.UTF_8)))
                .list();
        if (batch.isEmpty()) {
            return;
        }
        Set<UUID> ok = publisher.publish(batch, confirmTimeout);
        if (!ok.isEmpty()) {
            jdbc.sql("update outbox_message set published_at = :at where message_id in (:ids)")
                    .param("at", Timestamp.from(clock.instant()))
                    .param("ids", ok)
                    .update();
        }
    }
}
