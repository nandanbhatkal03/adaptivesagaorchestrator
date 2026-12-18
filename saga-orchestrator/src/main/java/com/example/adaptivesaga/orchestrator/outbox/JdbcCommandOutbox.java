package com.example.adaptivesaga.orchestrator.outbox;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.MessagingTopology;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.contracts.enums.Participant;
import com.example.adaptivesaga.orchestrator.application.CommandPublisher;
import java.nio.charset.StandardCharsets;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/** Writes commands to {@code orchestrator_outbox} in the caller's transaction. */
@Component
class JdbcCommandOutbox implements CommandPublisher {

    private final JdbcClient jdbc;
    private final EnvelopeCodec codec;

    JdbcCommandOutbox(JdbcClient jdbc, EnvelopeCodec codec) {
        this.jdbc = jdbc;
        this.codec = codec;
    }

    @Override
    public void enqueue(MessageEnvelope command) {
        Participant target = command.type()
                .target()
                .orElseThrow(() -> new IllegalArgumentException(command.type() + " is not a command"));
        jdbc.sql("""
                        insert into orchestrator_outbox (message_id, saga_id, message_type, exchange, routing_key, envelope)
                        values (:id, :sagaId, :type, :exchange, :routingKey, cast(:envelope as json))""")
                .param("id", command.messageId())
                .param("sagaId", command.sagaId())
                .param("type", command.type().name())
                .param("exchange", MessagingTopology.COMMANDS_EXCHANGE)
                .param("routingKey", target.commandRoutingKey())
                .param("envelope", new String(codec.encode(command), StandardCharsets.UTF_8))
                .update();
    }
}
