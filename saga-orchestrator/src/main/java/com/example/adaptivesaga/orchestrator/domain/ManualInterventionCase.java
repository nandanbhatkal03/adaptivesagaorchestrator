package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.enums.StepName;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/** A recovery case that needs a person ({@code manual_intervention}, ADR-0003). */
public record ManualInterventionCase(UUID caseId, StepName stepName, String reason, Instant createdAt) {

    public ManualInterventionCase {
        Objects.requireNonNull(caseId, "caseId");
        Objects.requireNonNull(stepName, "stepName");
        Objects.requireNonNull(reason, "reason");
        Objects.requireNonNull(createdAt, "createdAt");
    }
}
