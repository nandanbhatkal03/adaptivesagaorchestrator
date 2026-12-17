package com.example.adaptivesaga.contracts;

import com.example.adaptivesaga.contracts.enums.Participant;

/**
 * RabbitMQ names shared by publishers and consumers. They must match
 * {@code infrastructure/rabbitmq/definitions.json}; {@code TopologyDefinitionsTest} checks this.
 */
public final class MessagingTopology {

    /** Direct exchange; orchestrator publishes commands with {@link Participant#commandRoutingKey()}. */
    public static final String COMMANDS_EXCHANGE = "saga.commands";

    /** Topic exchange; participants publish replies with {@link Participant#replyRoutingKey()}. */
    public static final String EVENTS_EXCHANGE = "saga.events";

    /** Direct exchange receiving dead-lettered messages, routed to one DLQ per queue. */
    public static final String DEAD_LETTER_EXCHANGE = "saga.dlx";

    public static final String ORCHESTRATOR_REPLY_QUEUE = "orchestrator.replies";
    public static final String ORCHESTRATOR_REPLY_BINDING = "reply.*";

    private MessagingTopology() {}

    public static String deadLetterQueueFor(String queue) {
        return queue + ".dlq";
    }
}
