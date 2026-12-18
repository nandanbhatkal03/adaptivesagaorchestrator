package com.example.adaptivesaga.orchestrator.recoverypolicy;

import java.time.Duration;
import java.util.Objects;

/**
 * A policy's answer, written to {@code recovery_decision} with the policy version.
 *
 * @param delay how long to wait before the retry; {@link Duration#ZERO} unless the action is RETRY or DEFER
 * @param failureClass the label recorded for the failure (B0: the raw {@link FailureKind}; M5: a category)
 * @param reason why this rule fired, in words, for the audit trail
 */
public record RecoveryDecision(
        RecoveryAction action, Duration delay, String failureClass, String reason, String policyVersion) {

    public RecoveryDecision {
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(delay, "delay");
        Objects.requireNonNull(failureClass, "failureClass");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(policyVersion, "policyVersion");
        if (delay.isNegative()) {
            throw new IllegalArgumentException("delay must not be negative");
        }
    }
}
