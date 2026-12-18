package com.example.adaptivesaga.orchestrator.recoverypolicy;

/** {@code saga.recovery.mode} (ADR-0004). Only {@link #FIXED} exists until M5. */
public enum RecoveryMode {
    /** B0: no classifier; every failure is retried within the budget, then compensated. */
    FIXED,
    /** P1/P2: the failure classifier chooses the action (M5). */
    FAILURE_AWARE
}
