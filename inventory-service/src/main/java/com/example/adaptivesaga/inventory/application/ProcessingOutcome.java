package com.example.adaptivesaga.inventory.application;

public enum ProcessingOutcome {
    /** The command ran; its result was recorded (unless it failed technically) and a reply was enqueued. */
    EXECUTED,
    /** Same idempotency key seen before: the recorded result was re-sent, nothing executed. */
    REPLAYED,
    /** Same message ID seen before: nothing to do, its reply is already in the outbox. */
    DUPLICATE
}
