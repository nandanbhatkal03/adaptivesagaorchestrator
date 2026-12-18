package com.example.adaptivesaga.inventory.outbox;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.MessagingTopology;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.inventory.application.ReplyOutbox;
import com.example.adaptivesaga.inventory.application.ServiceIdentity;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

@Component
class JdbcReplyOutbox implements ReplyOutbox {

    private final JdbcClient jdbc;
    private final EnvelopeCodec codec;

    JdbcReplyOutbox(JdbcClient jdbc, EnvelopeCodec codec) {
        this.jdbc = jdbc;
        this.codec = codec;
    }

    @Override
    public void enqueue(MessageEnvelope reply) {
        jdbc.sql("""
                        insert into outbox_message (message_id, saga_id, message_type, exchange, routing_key, envelope)
                        values (:id, :sagaId, :type, :exchange, :routingKey, cast(:envelope as json))""")
                .param("id", reply.messageId())
                .param("sagaId", reply.sagaId())
                .param("type", reply.type().name())
                .param("exchange", MessagingTopology.EVENTS_EXCHANGE)
                .param("routingKey", ServiceIdentity.SELF.replyRoutingKey())
                .param("envelope", new String(codec.encode(reply), StandardCharsets.UTF_8))
                .update();
    }
}
