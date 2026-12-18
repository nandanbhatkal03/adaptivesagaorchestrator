package com.example.adaptivesaga.orchestrator.inbox;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.orchestrator.application.ReplyInbox;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** {@code orchestrator_inbox}: the primary key on {@code message_id} detects redeliveries (ADR-0005). */
@Component
class JdbcReplyInbox implements ReplyInbox {

    static final String CONSUMER = "saga-orchestrator";

    private final JdbcClient jdbc;

    JdbcReplyInbox(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public boolean recordApplied(MessageEnvelope reply) {
        return insert(reply, "APPLIED", "do nothing") == 1;
    }

    @Override
    public void recordStale(MessageEnvelope reply) {
        insert(reply, "STALE", "do update set processing_status = 'STALE'");
    }

    private int insert(MessageEnvelope reply, String status, String onConflict) {
        return jdbc.sql(
                        "insert into orchestrator_inbox (message_id, consumer_name, message_type, saga_id, processing_status)"
                                + " values (:id, :consumer, :type, :sagaId, :status) on conflict (message_id) "
                                + onConflict)
                .param("id", reply.messageId())
                .param("consumer", CONSUMER)
                .param("type", reply.type().name())
                .param("sagaId", reply.sagaId())
                .param("status", status)
                .update();
    }
}
