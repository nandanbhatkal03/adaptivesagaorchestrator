package com.example.adaptivesaga.orchestrator.recoverypolicy;

import com.example.adaptivesaga.contracts.enums.StepAction;
import java.time.Duration;
import java.util.Objects;

/**
 * B0, the strong fixed-policy baseline (ADR-0004). It has no failure classifier, so it cannot tell a
 * transient error from a business rejection or a timeout, and treats them all the same way:
 *
 * <ul>
 *   <li><b>Forward step:</b> retry with the same idempotency key while the shared budget allows it, then
 *       COMPENSATE. Retrying a business rejection is deliberate: that is what a fixed retry limit does, and
 *       the participant's idempotency record makes the repeat harmless (it re-sends the stored rejection).
 *   <li><b>Compensation:</b> retry within the same budget, then ESCALATE, because giving up on a
 *       compensation silently would break invariant 5.
 * </ul>
 */
public final class FixedRecoveryPolicy implements RecoveryPolicy {

    private final RetrySettings settings;

    public FixedRecoveryPolicy(RetrySettings settings) {
        this.settings = Objects.requireNonNull(settings, "settings");
    }

    @Override
    public RecoveryMode mode() {
        return RecoveryMode.FIXED;
    }

    @Override
    public RecoveryDecision decide(Failure failure, StepContext step) {
        String failureClass = failure.kind().name();
        Duration delay = settings.delayBeforeRetry(step.attemptsSoFar(), step.jitter());
        if (settings.allowsRetry(step.attemptsSoFar(), step.firstAttemptAt(), step.now(), delay)) {
            return new RecoveryDecision(
                    RecoveryAction.RETRY,
                    delay,
                    failureClass,
                    "fixed policy retries every failure within the budget (attempt " + step.attemptsSoFar() + " of "
                            + settings.maxAttempts() + ")",
                    settings.policyVersion());
        }
        if (step.action() == StepAction.COMPENSATE) {
            return new RecoveryDecision(
                    RecoveryAction.ESCALATE,
                    Duration.ZERO,
                    failureClass,
                    "compensation retry budget exhausted after " + step.attemptsSoFar() + " attempts",
                    settings.policyVersion());
        }
        return new RecoveryDecision(
                RecoveryAction.COMPENSATE,
                Duration.ZERO,
                failureClass,
                "retry budget exhausted after " + step.attemptsSoFar() + " attempts; compensate succeeded steps",
                settings.policyVersion());
    }
}
