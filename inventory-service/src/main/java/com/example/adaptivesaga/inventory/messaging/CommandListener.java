package com.example.adaptivesaga.inventory.messaging;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.codec.EnvelopeCodec;
import com.example.adaptivesaga.contracts.codec.MalformedMessageException;
import com.example.adaptivesaga.inventory.application.CommandProcessor;
import com.example.adaptivesaga.inventory.application.ProcessingOutcome;
import com.example.adaptivesaga.inventory.application.ServiceIdentity;
import com.rabbitmq.client.Channel;
import java.io.IOException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.stereotype.Component;

/**
 * Consumes this participant's command queue. Acknowledges only after the local transaction committed;
 * malformed messages and commands meant for another participant are dead-lettered; other failures are
 * requeued until the queue's delivery limit dead-letters them (ADR-0005 §4).
 */
@Component
class CommandListener {

    private static final Logger log = LoggerFactory.getLogger(CommandListener.class);

    private final EnvelopeCodec codec;
    private final CommandProcessor processor;

    CommandListener(EnvelopeCodec codec, CommandProcessor processor) {
        this.codec = codec;
        this.processor = processor;
    }

    @RabbitListener(
            queues = "#{T(com.example.adaptivesaga.inventory.application.ServiceIdentity).SELF.commandQueue()}",
            ackMode = "MANUAL")
    void onCommand(Message message, Channel channel) throws IOException {
        long tag = message.getMessageProperties().getDeliveryTag();
        MessageEnvelope command;
        try {
            command = codec.decode(message.getBody());
        } catch (MalformedMessageException e) { // includes UnsupportedSchemaVersionException
            log.warn(
                    "dead-lettering malformed command {}: {}",
                    message.getMessageProperties().getMessageId(),
                    e.getMessage());
            channel.basicReject(tag, false);
            return;
        }
        if (command.type().target().orElse(null) != ServiceIdentity.SELF) {
            log.warn("dead-lettering {}: not a command for {}", command.type(), ServiceIdentity.SELF);
            channel.basicReject(tag, false);
            return;
        }
        try (var _ = MDC.putCloseable("sagaId", command.sagaId().toString());
                var _ = MDC.putCloseable(
                        "correlationId", command.correlationId().toString());
                var _ = MDC.putCloseable("stepName", command.stepName().name())) {
            ProcessingOutcome outcome = processor.process(command);
            log.info("{} {} ({})", outcome, command.type(), command.idempotencyKey());
            channel.basicAck(tag, false);
        } catch (RuntimeException e) {
            log.error("command {} failed; requeueing", command.messageId(), e);
            channel.basicNack(tag, false, true);
        }
    }
}
