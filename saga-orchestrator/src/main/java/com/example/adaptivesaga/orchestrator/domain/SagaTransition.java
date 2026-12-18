package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.Objects;

/**
 * One applied transition, written to {@code saga_transition} in the same transaction.
 *
 * @param stepName {@code null} for Saga-level transitions
 * @param from {@code null} for the initial transition into {@code STARTED}/{@code PENDING}
 */
public record SagaTransition(
        TransitionScope scope, StepName stepName, String from, String to, String reason, Instant at) {

    public SagaTransition {
        Objects.requireNonNull(scope, "scope");
        Objects.requireNonNull(to, "to");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(at, "at");
        if ((scope == TransitionScope.STEP) != (stepName != null)) {
            throw new IllegalArgumentException("a step transition needs a step name; a Saga transition has none");
        }
    }
}
