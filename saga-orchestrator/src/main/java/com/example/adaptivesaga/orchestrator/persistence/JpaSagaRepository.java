package com.example.adaptivesaga.orchestrator.persistence;

import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.orchestrator.application.SagaRepository;
import com.example.adaptivesaga.orchestrator.domain.CompensationExecution;
import com.example.adaptivesaga.orchestrator.domain.CompensationStatus;
import com.example.adaptivesaga.orchestrator.domain.ManualInterventionCase;
import com.example.adaptivesaga.orchestrator.domain.OrderSagaData;
import com.example.adaptivesaga.orchestrator.domain.RecoveryDecisionRecord;
import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import com.example.adaptivesaga.orchestrator.domain.SagaTransition;
import com.example.adaptivesaga.orchestrator.domain.StepExecution;
import com.example.adaptivesaga.orchestrator.domain.StepStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import tools.jackson.databind.json.JsonMapper;

/**
 * {@link SagaRepository} on JPA (aggregate with optimistic locking) plus {@link JdbcClient} for the
 * append-only audit tables and the {@code SKIP LOCKED} claim (ADR-0007 §1). {@code @Repository} makes Spring
 * translate JPA exceptions, so a version conflict surfaces as {@link OptimisticLockingFailureException}.
 */
@Repository
class JpaSagaRepository implements SagaRepository {

    @PersistenceContext
    private EntityManager em;

    private final JdbcClient jdbc;
    private final JsonMapper json;

    JpaSagaRepository(JdbcClient jdbc, JsonMapper json) {
        this.jdbc = jdbc;
        this.json = json;
    }

    @Override
    public Optional<SagaInstance> load(UUID sagaId) {
        return Optional.ofNullable(em.find(SagaInstanceEntity.class, sagaId)).map(this::toDomain);
    }

    @Override
    public void save(SagaInstance saga) {
        SagaInstanceEntity entity;
        if (saga.isNew()) {
            entity = new SagaInstanceEntity();
            entity.sagaId = saga.id();
            entity.sagaType = saga.sagaType();
            entity.businessKey = saga.businessKey();
            entity.recoveryMode = saga.recoveryMode();
            entity.correlationId = saga.correlationId();
            entity.sagaData = json.writeValueAsString(saga.data());
            entity.createdAt = saga.createdAt();
            copy(saga, entity);
            em.persist(entity);
        } else {
            entity = em.find(SagaInstanceEntity.class, saga.id());
            if (entity == null || !Objects.equals(entity.version, saga.version())) {
                throw new OptimisticLockingFailureException("saga " + saga.id() + " changed since it was loaded");
            }
            copy(saga, entity);
        }
        em.flush();
        saga.pendingTransitions().forEach(t -> insertTransition(saga.id(), t));
        saga.pendingDecisions().forEach(d -> insertDecision(saga.id(), d));
        saga.pendingManualCases().forEach(c -> insertManualCase(saga.id(), c));
        saga.clearPending();
    }

    @Override
    public Optional<UUID> claimNextDue(Instant now, Set<UUID> exclude) {
        String notExcluded = exclude.isEmpty() ? "" : " and saga_id not in (:exclude)";
        JdbcClient.StatementSpec claim = jdbc.sql("select saga_id from saga_instance where next_wakeup_at <= :now"
                        + notExcluded + " order by next_wakeup_at limit 1 for update skip locked")
                .param("now", Timestamp.from(now));
        if (!exclude.isEmpty()) {
            claim = claim.param("exclude", exclude);
        }
        return claim.query(UUID.class).optional();
    }

    private void copy(SagaInstance saga, SagaInstanceEntity entity) {
        entity.status = saga.status().name();
        entity.nextWakeupAt = saga.nextWakeupAt();
        entity.updatedAt = saga.updatedAt();
        Map<UUID, StepExecutionEntity> steps =
                entity.steps.stream().collect(Collectors.toMap(s -> s.id, Function.identity()));
        for (StepExecution step : saga.steps()) {
            StepExecutionEntity e = steps.get(step.id());
            if (e == null) {
                e = new StepExecutionEntity();
                e.id = step.id();
                e.saga = entity;
                e.stepName = step.name().name();
                e.stepOrder = (short) step.order();
                entity.steps.add(e);
            }
            e.status = step.status().name();
            e.attemptCount = step.attemptCount();
            e.lastErrorClass = step.lastErrorClass();
            e.lastErrorCode = step.lastErrorCode();
            e.commandMessageId = step.commandMessageId();
            e.firstAttemptAt = step.firstAttemptAt();
            e.inProgressAt = step.inProgressAt();
            e.nextAttemptAt = step.nextAttemptAt();
            e.startedAt = step.startedAt();
            e.completedAt = step.completedAt();
        }
        Map<UUID, CompensationExecutionEntity> comps =
                entity.compensations.stream().collect(Collectors.toMap(c -> c.id, Function.identity()));
        for (CompensationExecution comp : saga.compensations()) {
            CompensationExecutionEntity e = comps.get(comp.id());
            if (e == null) {
                e = new CompensationExecutionEntity();
                e.id = comp.id();
                e.saga = entity;
                e.stepName = comp.stepName().name();
                entity.compensations.add(e);
            }
            e.status = comp.status().name();
            e.attemptCount = comp.attemptCount();
            e.lastError = comp.lastError();
            e.commandMessageId = comp.commandMessageId();
            e.firstAttemptAt = comp.firstAttemptAt();
            e.inProgressAt = comp.inProgressAt();
            e.nextAttemptAt = comp.nextAttemptAt();
            e.completedAt = comp.completedAt();
        }
    }

    private SagaInstance toDomain(SagaInstanceEntity e) {
        return SagaInstance.rehydrate(
                e.sagaId,
                e.sagaType,
                e.businessKey,
                e.recoveryMode,
                e.correlationId,
                json.readValue(e.sagaData, OrderSagaData.class),
                SagaStatus.valueOf(e.status),
                e.createdAt,
                e.updatedAt,
                e.nextWakeupAt,
                e.version,
                e.steps.stream()
                        .map(s -> StepExecution.rehydrate(
                                s.id,
                                StepName.valueOf(s.stepName),
                                s.stepOrder,
                                StepStatus.valueOf(s.status),
                                s.attemptCount,
                                s.lastErrorClass,
                                s.lastErrorCode,
                                s.commandMessageId,
                                s.firstAttemptAt,
                                s.inProgressAt,
                                s.nextAttemptAt,
                                s.startedAt,
                                s.completedAt))
                        .toList(),
                e.compensations.stream()
                        .map(c -> CompensationExecution.rehydrate(
                                c.id,
                                StepName.valueOf(c.stepName),
                                CompensationStatus.valueOf(c.status),
                                c.attemptCount,
                                c.lastError,
                                c.commandMessageId,
                                c.firstAttemptAt,
                                c.inProgressAt,
                                c.nextAttemptAt,
                                c.completedAt))
                        .toList());
    }

    private void insertTransition(UUID sagaId, SagaTransition t) {
        jdbc.sql("""
                        insert into saga_transition (saga_id, scope, step_name, from_status, to_status, reason, occurred_at)
                        values (:sagaId, :scope, :stepName, :from, :to, :reason, :at)""")
                .param("sagaId", sagaId)
                .param("scope", t.scope().name())
                .param("stepName", t.stepName() == null ? null : t.stepName().name())
                .param("from", t.from())
                .param("to", t.to())
                .param("reason", truncate(t.reason(), 256))
                .param("at", Timestamp.from(t.at()))
                .update();
    }

    private void insertDecision(UUID sagaId, RecoveryDecisionRecord d) {
        jdbc.sql("""
                        insert into recovery_decision (decision_id, saga_id, step_name, step_action, failure_class,
                            selected_action, attempt, delay_ms, recovery_mode, policy_version, reason, decision_time)
                        values (:id, :sagaId, :stepName, :stepAction, :failureClass, :action, :attempt, :delayMs,
                            :mode, :policyVersion, :reason, :at)""")
                .param("id", d.decisionId())
                .param("sagaId", sagaId)
                .param("stepName", d.stepName().name())
                .param("stepAction", d.stepAction().name())
                .param("failureClass", d.failureClass())
                .param("action", d.selectedAction())
                .param("attempt", d.attempt())
                .param("delayMs", d.delay() == null ? null : d.delay().toMillis())
                .param("mode", d.recoveryMode())
                .param("policyVersion", d.policyVersion())
                .param("reason", truncate(d.reason(), 512))
                .param("at", Timestamp.from(d.decidedAt()))
                .update();
    }

    private void insertManualCase(UUID sagaId, ManualInterventionCase c) {
        jdbc.sql("""
                        insert into manual_intervention (case_id, saga_id, step_name, reason, created_at)
                        values (:id, :sagaId, :stepName, :reason, :at)""")
                .param("id", c.caseId())
                .param("sagaId", sagaId)
                .param("stepName", c.stepName().name())
                .param("reason", truncate(c.reason(), 512))
                .param("at", Timestamp.from(c.createdAt()))
                .update();
    }

    private static String truncate(String value, int max) {
        return value.length() <= max ? value : value.substring(0, max);
    }
}
