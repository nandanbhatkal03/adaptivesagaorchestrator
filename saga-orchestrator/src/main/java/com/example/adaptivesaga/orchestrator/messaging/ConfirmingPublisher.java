package com.example.adaptivesaga.orchestrator.messaging;

import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.core.MessageProperties;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes a batch as persistent messages on one channel and waits for the broker's publisher confirms
 * (build prompt §5.1). Messages the broker returned as unroutable are not reported as published, so the
 * outbox keeps them.
 */
@Component
public class ConfirmingPublisher {

    private static final Logger log = LoggerFactory.getLogger(ConfirmingPublisher.class);

    private final RabbitTemplate rabbit;
    private final Set<String> returned = ConcurrentHashMap.newKeySet();

    public ConfirmingPublisher(RabbitTemplate rabbit) {
        this.rabbit = rabbit;
        this.rabbit.setMandatory(true);
        this.rabbit.setReturnsCallback(r -> {
            String id = r.getMessage().getMessageProperties().getMessageId();
            log.error("broker returned message {} as unroutable: {} {}", id, r.getReplyCode(), r.getReplyText());
            returned.add(id);
        });
    }

    /**
     * @return the IDs the broker confirmed and routed
     * @throws org.springframework.amqp.AmqpException if the broker nacks or does not confirm in time
     */
    public Set<UUID> publish(List<OutboundMessage> batch, Duration confirmTimeout) {
        rabbit.invoke(ops -> {
            for (OutboundMessage m : batch) {
                MessageProperties props = new MessageProperties();
                props.setContentType(MessageProperties.CONTENT_TYPE_JSON);
                props.setContentEncoding("UTF-8");
                props.setDeliveryMode(MessageDeliveryMode.PERSISTENT);
                props.setMessageId(m.messageId().toString());
                props.setCorrelationId(m.correlationId().toString());
                props.setType(m.type());
                ops.send(m.exchange(), m.routingKey(), new Message(m.body(), props));
            }
            ops.waitForConfirmsOrDie(confirmTimeout.toMillis());
            return null;
        });
        Set<UUID> confirmed = new HashSet<>();
        for (OutboundMessage m : batch) {
            if (!returned.remove(m.messageId().toString())) {
                confirmed.add(m.messageId());
            }
        }
        return confirmed;
    }
}
