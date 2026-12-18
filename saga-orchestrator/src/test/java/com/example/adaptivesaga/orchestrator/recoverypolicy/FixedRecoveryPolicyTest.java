package com.example.adaptivesaga.orchestrator.recoverypolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Duration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.EnumSource;

class FixedRecoveryPolicyTest {

    private static final Instant T0 = Instant.parse("2026-12-18T10:00:00Z");
    private static final RetrySettings SETTINGS = new RetrySettings(
            3, Duration.ofSeconds(5), Duration.ofMillis(200), Duration.ofSeconds(1), Duration.ofMillis(100), "B0-v1");
    private final FixedRecoveryPolicy policy = new FixedRecoveryPolicy(SETTINGS);

    @ParameterizedTest
    @CsvSource({"1, 0.0, 200", "2, 0.0, 400", "3, 0.0, 800", "4, 0.0, 1000", "40, 0.0, 1000", "1, 0.5, 250"})
    void backoffIsExponentialCappedPlusJitter(int retry, double jitter, long expectedMillis) {
        assertThat(SETTINGS.delayBeforeRetry(retry, jitter)).isEqualTo(Duration.ofMillis(expectedMillis));
    }

    @ParameterizedTest
    @EnumSource(FailureKind.class)
    void b0RetriesEveryKindOfFailureWhileBudgetRemains(FailureKind kind) {
        RecoveryDecision d = policy.decide(new Failure(kind, "E", false, "d"), ctx(StepAction.EXECUTE, 1, T0));

        assertThat(d.action()).isEqualTo(RecoveryAction.RETRY);
        assertThat(d.delay()).isEqualTo(Duration.ofMillis(200));
        assertThat(d.failureClass()).isEqualTo(kind.name());
        assertThat(d.policyVersion()).isEqualTo("B0-v1");
    }

    @Test
    void b0CompensatesWhenAttemptsAreUsedUp() {
        RecoveryDecision d = policy.decide(Failure.timeout(), ctx(StepAction.EXECUTE, 3, T0));
        assertThat(d.action()).isEqualTo(RecoveryAction.COMPENSATE);
        assertThat(d.delay()).isZero();
    }

    @Test
    void b0CompensatesWhenTheRetryWouldStartAfterMaxElapsed() {
        RecoveryDecision d = policy.decide(Failure.timeout(), ctx(StepAction.EXECUTE, 1, T0.plusMillis(4_900)));
        assertThat(d.action()).isEqualTo(RecoveryAction.COMPENSATE);
    }

    @Test
    void b0EscalatesAnExhaustedCompensationInsteadOfGivingUpSilently() {
        assertThat(policy.decide(Failure.timeout(), ctx(StepAction.COMPENSATE, 1, T0))
                        .action())
                .isEqualTo(RecoveryAction.RETRY);
        assertThat(policy.decide(Failure.timeout(), ctx(StepAction.COMPENSATE, 3, T0))
                        .action())
                .isEqualTo(RecoveryAction.ESCALATE);
    }

    @Test
    void invalidSettingsAndContextsAreRejected() {
        assertThatThrownBy(() ->
                        new RetrySettings(0, Duration.ofSeconds(1), Duration.ZERO, Duration.ZERO, Duration.ZERO, "v"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RetrySettings(
                        1, Duration.ofSeconds(1), Duration.ofSeconds(2), Duration.ofSeconds(1), Duration.ZERO, "v"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new StepContext(StepName.CREATE_ORDER, StepAction.EXECUTE, 1, T0, T0, 1.0))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> SETTINGS.delayBeforeRetry(0, 0.0)).isInstanceOf(IllegalArgumentException.class);
        assertThat(policy.mode()).isEqualTo(RecoveryMode.FIXED);
    }

    private static StepContext ctx(StepAction action, int attempts, Instant now) {
        return new StepContext(StepName.AUTHORIZE_PAYMENT, action, attempts, T0, now, 0.0);
    }
}
