package com.example.adaptivesaga.contracts.enums;

/** Whether a message performs a step's forward operation or its compensation. Part of the idempotency key. */
public enum StepAction {
    EXECUTE,
    COMPENSATE
}
