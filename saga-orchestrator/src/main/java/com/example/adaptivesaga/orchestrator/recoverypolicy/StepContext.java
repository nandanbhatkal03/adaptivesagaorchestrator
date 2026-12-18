package com.example.adaptivesaga.orchestrator.recoverypolicy;

import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.Objects;

/**
 * Everything a policy may look at besides the failure. The caller supplies {@code now} and the
 * {@code jitter} sample, so a policy is a pure function of its arguments (build prompt §4.3).
 *
 * @param attemptsSoFar commands already sent for this operation, including the one that failed
 * @param firstAttemptAt when the first command of this operation was sent
 * @param jitter a sample in [0, 1) from the seeded {@code JitterSource}
 */
public record StepContext(
        StepName stepName, StepAction action, int attemptsSoFar, Instant firstAttemptAt, Instant now, double jitter) {

    public StepContext {
        Objects.requireNonNull(stepName, "stepName");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(firstAttemptAt, "firstAttemptAt");
        Objects.requireNonNull(now, "now");
        if (attemptsSoFar < 1) {
            throw new IllegalArgumentException("attemptsSoFar must be at least 1");
        }
        if (jitter < 0.0 || jitter >= 1.0) {
            throw new IllegalArgumentException("jitter must be in [0, 1)");
        }
    }
}
