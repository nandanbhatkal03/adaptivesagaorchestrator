package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.orchestrator.domain.SagaStatus;
import java.util.UUID;

public record StartedSaga(UUID sagaId, UUID orderId, SagaStatus status) {}
