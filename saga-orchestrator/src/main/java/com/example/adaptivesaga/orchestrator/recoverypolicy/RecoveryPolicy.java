package com.example.adaptivesaga.orchestrator.recoverypolicy;

/**
 * Chooses how to react to one failed attempt (build prompt §4.3). Implementations are pure functions:
 * no I/O, no clock and no randomness of their own, so they can be tested exhaustively and replayed.
 * Selected by {@code saga.recovery.mode}: {@link FixedRecoveryPolicy} (B0) now; the failure-aware
 * policy in M5.
 */
public interface RecoveryPolicy {

    RecoveryMode mode();

    RecoveryDecision decide(Failure failure, StepContext step);
}
