package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/** The input of one order Saga; every command of the Saga is built from it. */
public record OrderSagaData(UUID orderId, String customerId, List<OrderLine> lines, Money total) {

    public OrderSagaData {
        Objects.requireNonNull(orderId, "orderId");
        Objects.requireNonNull(customerId, "customerId");
        Objects.requireNonNull(total, "total");
        lines = List.copyOf(Objects.requireNonNull(lines, "lines"));
        if (lines.isEmpty()) {
            throw new IllegalArgumentException("an order needs at least one line");
        }
        if (new HashSet<>(lines.stream().map(OrderLine::sku).toList()).size() != lines.size()) {
            throw new IllegalArgumentException("each SKU may appear only once per order");
        }
        if (total.amount().signum() <= 0) {
            throw new IllegalArgumentException("total must be positive, because payment authorises it");
        }
    }
}
