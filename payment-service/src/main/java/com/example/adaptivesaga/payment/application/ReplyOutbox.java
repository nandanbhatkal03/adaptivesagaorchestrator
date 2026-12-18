package com.example.adaptivesaga.payment.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/** Writes a reply to {@code outbox_message} in the current transaction; the relay publishes it. */
public interface ReplyOutbox {

    void enqueue(MessageEnvelope reply);
}
