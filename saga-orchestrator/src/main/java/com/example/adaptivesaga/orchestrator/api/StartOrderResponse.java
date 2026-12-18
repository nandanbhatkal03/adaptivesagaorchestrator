package com.example.adaptivesaga.orchestrator.api;

import java.util.UUID;

/** Answer to {@code POST /api/orders}: the Saga runs asynchronously; poll the links for its progress. */
public record StartOrderResponse(UUID sagaId, UUID orderId, String status, String sagaUrl, String orderUrl) {}
