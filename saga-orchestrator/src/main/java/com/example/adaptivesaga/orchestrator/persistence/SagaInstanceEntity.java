package com.example.adaptivesaga.orchestrator.persistence;

import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** JPA mapping of {@code saga_instance}; never leaves the persistence package. */
@Entity
@Table(name = "saga_instance")
class SagaInstanceEntity {

    @Id
    @Column(name = "saga_id")
    UUID sagaId;

    @Column(name = "saga_type", nullable = false)
    String sagaType;

    @Column(name = "business_key", nullable = false)
    String businessKey;

    @Column(name = "status", nullable = false)
    String status;

    @Column(name = "recovery_mode", nullable = false)
    String recoveryMode;

    @Column(name = "correlation_id", nullable = false)
    UUID correlationId;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "saga_data", nullable = false, columnDefinition = "json")
    String sagaData;

    @Column(name = "next_wakeup_at")
    Instant nextWakeupAt;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    Long version;

    @OneToMany(mappedBy = "saga", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("stepOrder")
    List<StepExecutionEntity> steps = new ArrayList<>();

    @OneToMany(mappedBy = "saga", cascade = CascadeType.ALL, orphanRemoval = true)
    List<CompensationExecutionEntity> compensations = new ArrayList<>();
}
