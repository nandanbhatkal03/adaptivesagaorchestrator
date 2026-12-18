package com.example.adaptivesaga.payment.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/**
 * Deterministic transient faults for T02 (ADR-0007 §8). Only the {@code fault} profile installs a real
 * implementation; otherwise {@link #NONE} is used and no fault is ever injected.
 */
public interface TransientFaults {

    TransientFaults NONE = command -> false;

    /** Whether this delivery of the command should fail with a retryable {@code OPERATION_FAILED}. */
    boolean shouldFail(MessageEnvelope command);
}
