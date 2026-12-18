package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.orchestrator.domain.SagaInstance;
import java.time.Instant;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

/** Durable Saga state. Implementations hide the JPA entities (build prompt §4.3). */
public interface SagaRepository {

    Optional<SagaInstance> load(UUID sagaId);

    /**
     * Inserts or updates the Saga with its steps and compensations, and appends its pending transitions,
     * decisions and manual-intervention cases, then clears them. Must run inside a transaction.
     *
     * @throws org.springframework.dao.OptimisticLockingFailureException if another transaction changed the
     *     Saga since it was loaded
     */
    void save(SagaInstance saga);

    /**
     * Locks and returns the Saga with the earliest due {@code next_wakeup_at}, skipping Sagas locked by
     * other instances ({@code FOR UPDATE SKIP LOCKED}) and those in {@code exclude}. Must run inside the
     * transaction that processes it.
     */
    Optional<UUID> claimNextDue(Instant now, Set<UUID> exclude);
}
