package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/**
 * Writes a command to the orchestrator outbox in the current transaction. It never talks to the broker;
 * the outbox relay publishes it after the transaction commits (ADR-0005).
 */
public interface CommandPublisher {

    void enqueue(MessageEnvelope command);
}
