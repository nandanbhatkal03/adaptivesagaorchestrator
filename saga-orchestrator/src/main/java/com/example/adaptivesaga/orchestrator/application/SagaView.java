package com.example.adaptivesaga.orchestrator.application;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model of one Saga for {@code GET /api/sagas/{id}}: state, steps, compensations and the full transition history. */
public record SagaView(
        UUID sagaId,
        String sagaType,
        UUID orderId,
        String status,
        String recoveryMode,
        Instant createdAt,
        Instant updatedAt,
        List<Step> steps,
        List<Compensation> compensations,
        List<Transition> transitions) {

    public record Step(
            String stepName,
            String status,
            int attemptCount,
            String lastErrorClass,
            String lastErrorCode,
            Instant startedAt,
            Instant nextAttemptAt,
            Instant completedAt) {}

    public record Compensation(
            String stepName, String status, int attemptCount, String lastError, Instant completedAt) {}

    public record Transition(String scope, String stepName, String from, String to, String reason, Instant at) {}
}
