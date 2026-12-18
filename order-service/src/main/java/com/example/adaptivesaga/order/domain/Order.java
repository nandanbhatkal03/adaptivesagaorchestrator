package com.example.adaptivesaga.order.domain;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

/**
 * An order. It is created {@code PENDING}, becomes {@code APPROVED} when the Saga completes, or
 * {@code CANCELLED} when the Saga compensates it. Cancelling is a new business operation, not a rollback.
 */
public final class Order {

    private final UUID orderId;
    private final String customerId;
    private final List<OrderLine> lines;
    private final Money total;
    private OrderStatus status;

    private Order(UUID orderId, String customerId, List<OrderLine> lines, Money total, OrderStatus status) {
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.lines = List.copyOf(lines);
        this.total = Objects.requireNonNull(total, "total");
        this.status = Objects.requireNonNull(status, "status");
    }

    public static Order place(UUID orderId, String customerId, List<OrderLine> lines, Money total) {
        return new Order(orderId, customerId, lines, total, OrderStatus.PENDING);
    }

    public static Order rehydrate(
            UUID orderId, String customerId, List<OrderLine> lines, Money total, OrderStatus status) {
        return new Order(orderId, customerId, lines, total, status);
    }

    public boolean canApprove() {
        return status == OrderStatus.PENDING;
    }

    public void approve() {
        if (!canApprove()) {
            throw new IllegalStateException("order " + orderId + " is " + status + " and cannot be approved");
        }
        status = OrderStatus.APPROVED;
    }

    /** Pending or approved orders can be cancelled; cancelling a cancelled order changes nothing. */
    public void cancel() {
        if (status == OrderStatus.REJECTED) {
            throw new IllegalStateException("order " + orderId + " was rejected and cannot be cancelled");
        }
        status = OrderStatus.CANCELLED;
    }

    public UUID orderId() {
        return orderId;
    }

    public String customerId() {
        return customerId;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public Money total() {
        return total;
    }

    public OrderStatus status() {
        return status;
    }
}
