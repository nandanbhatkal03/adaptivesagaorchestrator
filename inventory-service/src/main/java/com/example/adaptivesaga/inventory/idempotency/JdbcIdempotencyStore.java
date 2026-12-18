package com.example.adaptivesaga.inventory.idempotency;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.inventory.application.CommandResult;
import com.example.adaptivesaga.inventory.application.IdempotencyStore;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Stores each result as an encoded reply envelope, so it is read back through the same strict codec that
 * reads messages from the broker.
 */
@Component
class JdbcIdempotencyStore implements IdempotencyStore {

    private final JdbcClient jdbc;
    private final EnvelopeCodec codec;

    JdbcIdempotencyStore(JdbcClient jdbc, EnvelopeCodec codec) {
        this.jdbc = jdbc;
        this.codec = codec;
    }

    @Override
    public Optional<Payload> recordedReply(IdempotencyKey key) {
        return jdbc.sql("select result_payload::text from idempotency_record where idempotency_key = :key")
                .param("key", key.value())
                .query(String.class)
                .optional()
                .map(json -> codec.decode(json.getBytes(StandardCharsets.UTF_8)).payload());
    }

    @Override
    public void record(MessageEnvelope command, CommandResult result) {
        String outcome = switch (result) {
            case CommandResult.Committed c -> "COMMITTED";
            case CommandResult.Rejected r -> "REJECTED";
            case CommandResult.Failed f -> throw new IllegalArgumentException("technical failures are not recorded");
        };
        MessageEnvelope reply = command.replyWith(Instant.EPOCH, result.reply());
        jdbc.sql("""
                        insert into idempotency_record (idempotency_key, saga_id, step_name, outcome, result_type, result_payload)
                        values (:key, :sagaId, :step, :outcome, :type, cast(:payload as json))""")
                .param("key", command.idempotencyKey().value())
                .param("sagaId", command.sagaId())
                .param("step", command.stepName().name())
                .param("outcome", outcome)
                .param("type", reply.type().name())
                .param("payload", new String(codec.encode(reply), StandardCharsets.UTF_8))
                .update();
    }
}
