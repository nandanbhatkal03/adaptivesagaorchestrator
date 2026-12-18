package com.example.adaptivesaga.orchestrator.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "compensation_execution")
class CompensationExecutionEntity {

    @Id
    @Column(name = "compensation_id")
    UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "saga_id", nullable = false)
    SagaInstanceEntity saga;

    @Column(name = "step_name", nullable = false)
    String stepName;

    @Column(name = "status", nullable = false)
    String status;

    @Column(name = "attempt_count", nullable = false)
    int attemptCount;

    @Column(name = "last_error")
    String lastError;

    @Column(name = "command_message_id")
    UUID commandMessageId;

    @Column(name = "first_attempt_at")
    Instant firstAttemptAt;

    @Column(name = "in_progress_at")
    Instant inProgressAt;

    @Column(name = "next_attempt_at")
    Instant nextAttemptAt;

    @Column(name = "completed_at")
    Instant completedAt;
}
