package com.example.adaptivesaga.order.application;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** Read model for {@code GET /api/orders/{orderId}}. */
public record OrderView(
        UUID orderId,
        String customerId,
        String status,
        BigDecimal totalAmount,
        String currency,
        List<Line> lines,
        Instant createdAt,
        Instant updatedAt) {

    public record Line(String sku, int quantity) {}
}
