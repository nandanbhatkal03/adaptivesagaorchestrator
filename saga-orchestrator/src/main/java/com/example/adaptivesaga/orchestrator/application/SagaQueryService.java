package com.example.adaptivesaga.orchestrator.application;

import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Service;

@Service
public class SagaQueryService {

    private final SagaHistory history;

    public SagaQueryService(SagaHistory history) {
        this.history = history;
    }

    public Optional<SagaView> find(UUID sagaId) {
        return history.find(sagaId);
    }
}
