package com.example.adaptivesaga.orchestrator;

import com.example.adaptivesaga.orchestrator.recoverypolicy.RecoveryMode;
import com.example.adaptivesaga.orchestrator.recoverypolicy.RetrySettings;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** {@code saga.*}: variant switches (ADR-0004) and every tunable value of the orchestrator. */
@Validated
@ConfigurationProperties("saga")
public record SagaProperties(
        @Valid @NotNull Recovery recovery,
        @Valid @NotNull RestartRecovery restartRecovery,
        @NotNull Duration stepTimeout,
        @Valid @NotNull Poller scheduler,
        @Valid @NotNull Outbox outbox) {

    public record Recovery(
            @NotNull RecoveryMode mode,
            @NotBlank String policyVersion,
            @Min(1) int maxAttempts,
            @NotNull Duration maxElapsed,
            @NotNull Duration baseDelay,
            @NotNull Duration maxDelay,
            @NotNull Duration maxJitter,
            long jitterSeed,
            @Valid @NotNull VerifyOutcome verifyOutcome) {

        public RetrySettings retrySettings() {
            return new RetrySettings(maxAttempts, maxElapsed, baseDelay, maxDelay, maxJitter, policyVersion);
        }
    }

    public record VerifyOutcome(boolean enabled) {}

    public record RestartRecovery(@NotNull Mode mode) {
        public enum Mode {
            OUTBOX_ONLY,
            FULL
        }
    }

    public record Poller(
            @NotNull Duration pollInterval, @Min(1) int batchSize) {}

    public record Outbox(
            @NotNull Duration pollInterval,
            @Min(1) int batchSize,
            @NotNull Duration confirmTimeout) {}
}
