package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/** {@code inbox_message}: one row per received message ID (ADR-0005). */
public interface InboxStore {

    /** @return {@code false} if this message ID was received before */
    boolean firstDelivery(MessageEnvelope message);
}
