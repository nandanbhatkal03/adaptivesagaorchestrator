package com.example.adaptivesaga.orchestrator.messaging;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.MessagingTopology;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.contracts.codec.MalformedMessageException;
import com.example.adaptivesaga.contracts.enums.MessageKind;
import com.example.adaptivesaga.orchestrator.application.ReplyOutcome;
import com.example.adaptivesaga.orchestrator.application.SagaService;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes participant replies. The message is acknowledged only after the local transaction committed;
 * malformed messages are rejected without requeue so they go to the dead-letter queue (ADR-0005 §4); any
 * other failure is requeued until the queue's delivery limit dead-letters it.
 */
@Component
class ReplyListener {

    private static final Logger log = LoggerFactory.getLogger(ReplyListener.class);

    private final EnvelopeCodec codec;
    private final SagaService sagas;

    ReplyListener(EnvelopeCodec codec, SagaService sagas) {
        this.codec = codec;
        this.sagas = sagas;
    }

    @RabbitListener(queues = MessagingTopology.ORCHESTRATOR_REPLY_QUEUE, ackMode = "MANUAL")
    void onReply(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        MessageEnvelope reply;
        try {
            reply = codec.decode(message.getBody());
        } catch (MalformedMessageException e) { // includes UnsupportedSchemaVersionException {
            log.warn(
                    "dead-lettering malformed reply {}: {}",
                    message.getMessageProperties().getMessageId(),
                    e.getMessage());
            channel.basicReject(tag, false);
            return;
        }
        if (reply.type().kind() != MessageKind.EVENT) {
            log.warn("dead-lettering {}: a command on the reply queue", reply.type());
            channel.basicReject(tag, false);
            return;
        }
        try (var _ = MDC.putCloseable("sagaId", reply.sagaId().toString());
                var _ = MDC.putCloseable("correlationId", reply.correlationId().toString());
                var _ = MDC.putCloseable("stepName", reply.stepName().name())) {
            ReplyOutcome outcome = sagas.handleReply(reply);
            if (outcome.applied()) {
                log.info("applied {}: {}", reply.type(), outcome.reason());
            } else {
                log.warn("ignored {} as stale: {}", reply.type(), outcome.reason());
            }
            channel.basicAck(tag, false);
        } catch (RuntimeException e) {
            log.error("reply {} failed; requeueing", reply.messageId(), e);
            channel.basicNack(tag, false, true);
        }
    }
}
