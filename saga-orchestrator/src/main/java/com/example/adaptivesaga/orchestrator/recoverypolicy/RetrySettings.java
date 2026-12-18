package com.example.adaptivesaga.orchestrator.recoverypolicy;

import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/**
 * The retry budget shared by every variant (ADR-0004, ADR-0007 §6). Values come from
 * {@code saga.recovery.*}; none are hard-coded.
 *
 * @param maxAttempts total commands per operation, the first attempt included
 * @param maxElapsed a retry is not scheduled if it would start later than this after the first attempt
 * @param maxJitter the jitter added to a delay is {@code sample · maxJitter}
 * @param policyVersion recorded with every decision so results can be traced to the exact parameters
 */
public record RetrySettings(
        int maxAttempts,
        Duration maxElapsed,
        Duration baseDelay,
        Duration maxDelay,
        Duration maxJitter,
        String policyVersion) {

    public RetrySettings {
        Objects.requireNonNull(maxElapsed, "maxElapsed");
        Objects.requireNonNull(baseDelay, "baseDelay");
        Objects.requireNonNull(maxDelay, "maxDelay");
        Objects.requireNonNull(maxJitter, "maxJitter");
        Objects.requireNonNull(policyVersion, "policyVersion");
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be at least 1");
        }
        if (baseDelay.isNegative() || maxDelay.compareTo(baseDelay) < 0 || maxJitter.isNegative()) {
            throw new IllegalArgumentException("need 0 <= baseDelay <= maxDelay and maxJitter >= 0");
        }
        if (!maxElapsed.isPositive()) {
            throw new IllegalArgumentException("maxElapsed must be positive");
        }
        if (policyVersion.isBlank()) {
            throw new IllegalArgumentException("policyVersion must not be blank");
        }
    }

    /**
     * Delay before retry number {@code retry} (1 for the first retry):
     * {@code min(maxDelay, baseDelay · 2^(retry-1)) + jitter · maxJitter} (blueprint §8.6).
     */
    public Duration delayBeforeRetry(int retry, double jitter) {
        if (retry < 1) {
            throw new IllegalArgumentException("retry must be at least 1");
        }
        int shift = Math.min(retry - 1, 30); // 2^30 · any sane base already exceeds maxDelay
        Duration exponential = baseDelay.multipliedBy(1L << shift);
        Duration capped = exponential.compareTo(maxDelay) > 0 ? maxDelay : exponential;
        long jitterNanos = (long) (maxJitter.toNanos() * jitter);
        return capped.plusNanos(jitterNanos);
    }

    /**
     * Whether a retry may still be scheduled.
     *
     * @return {@code true} while fewer than {@code maxAttempts} commands were sent and the retry would start
     *     within {@code maxElapsed} of the first attempt
     */
    public boolean allowsRetry(int attemptsSoFar, Instant firstAttemptAt, Instant now, Duration delay) {
        return attemptsSoFar < maxAttempts && !now.plus(delay).isAfter(firstAttemptAt.plus(maxElapsed));
    }
}
