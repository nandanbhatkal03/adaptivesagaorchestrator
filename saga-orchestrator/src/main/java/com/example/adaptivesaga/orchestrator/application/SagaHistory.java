package com.example.adaptivesaga.orchestrator.application;

import java.util.Optional;
import java.util.UUID;

/** Read-only access to Saga state and history. */
public interface SagaHistory {

    Optional<SagaView> find(UUID sagaId);
}
