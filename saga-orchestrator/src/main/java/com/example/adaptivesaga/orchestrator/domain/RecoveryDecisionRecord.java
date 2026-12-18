package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Audit row for one recovery-policy decision ({@code recovery_decision}).
 *
 * @param delay {@code null} unless the action schedules a retry
 */
public record RecoveryDecisionRecord(
        UUID decisionId,
        StepName stepName,
        StepAction stepAction,
        String failureClass,
        String selectedAction,
        int attempt,
        Duration delay,
        String recoveryMode,
        String policyVersion,
        String reason,
        Instant decidedAt) {

    public RecoveryDecisionRecord {
        Objects.requireNonNull(decisionId, "decisionId");
        Objects.requireNonNull(stepName, "stepName");
        Objects.requireNonNull(stepAction, "stepAction");
        Objects.requireNonNull(failureClass, "failureClass");
        Objects.requireNonNull(selectedAction, "selectedAction");
        Objects.requireNonNull(recoveryMode, "recoveryMode");
        Objects.requireNonNull(policyVersion, "policyVersion");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(decidedAt, "decidedAt");
    }
}
