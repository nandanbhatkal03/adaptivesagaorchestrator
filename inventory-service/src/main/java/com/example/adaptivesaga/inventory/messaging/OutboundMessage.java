package com.example.adaptivesaga.inventory.messaging;

import java.util.UUID;

/** One outbox row ready to publish; {@code body} is the exact encoded envelope. */
public record OutboundMessage(
        UUID messageId, UUID correlationId, String type, String exchange, String routingKey, byte[] body) {}
