package com.example.adaptivesaga.orchestrator.recoverypolicy;

/**
 * What the orchestrator observed, before any classification. B0 treats all kinds alike; the M5
 * classifier maps them (with the error code and hint) to the failure categories of blueprint §8.6.
 */
public enum FailureKind {
    /** The participant's business rule rejected the operation (e.g. {@code INVENTORY_REJECTED}). */
    REJECTED,
    /** The participant replied {@code OPERATION_FAILED}. */
    OPERATION_FAILED,
    /** No reply arrived within the step timeout after the broker confirmed the command. */
    TIMEOUT
}
