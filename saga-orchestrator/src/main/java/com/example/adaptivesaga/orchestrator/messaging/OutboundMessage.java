package com.example.adaptivesaga.orchestrator.messaging;

import java.util.UUID;

/** One outbox row ready to publish; {@code body} is the exact encoded envelope. */
public record OutboundMessage(
        UUID messageId,
        UUID sagaId,
        UUID correlationId,
        String type,
        String exchange,
        String routingKey,
        byte[] body) {}
