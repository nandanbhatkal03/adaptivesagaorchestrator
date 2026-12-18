package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/** Deduplicates replies by message ID ({@code orchestrator_inbox}). */
public interface ReplyInbox {

    /**
     * Records the reply as applied, in the current transaction.
     *
     * @return {@code false} if this message ID was already recorded (a redelivery)
     */
    boolean recordApplied(MessageEnvelope reply);

    /** Marks an already recorded reply as stale, or records it as stale if it is not recorded yet. */
    void recordStale(MessageEnvelope reply);
}
