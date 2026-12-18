package com.example.adaptivesaga.payment.domain;

import com.example.adaptivesaga.contracts.dto.Money;
import java.math.BigDecimal;
import java.util.Objects;
import java.util.UUID;

/** A simulated payment (no real gateway, blueprint §8.1). At most one per order. */
public final class Payment {

    private final UUID paymentId;
    private final UUID orderId;
    private final String customerId;
    private final Money amount;
    private PaymentStatus status;

    private Payment(UUID paymentId, UUID orderId, String customerId, Money amount, PaymentStatus status) {
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.customerId = Objects.requireNonNull(customerId, "customerId");
        this.amount = Objects.requireNonNull(amount, "amount");
        this.status = Objects.requireNonNull(status, "status");
    }

    /**
     * Simulated authorisation: amounts above {@code declineAbove} are declined (deterministic T04 fault).
     */
    public static Payment authorize(
            UUID paymentId, UUID orderId, String customerId, Money amount, BigDecimal declineAbove) {
        if (amount.amount().signum() <= 0) {
            throw new IllegalArgumentException("amount must be positive");
        }
        PaymentStatus status =
                amount.amount().compareTo(declineAbove) > 0 ? PaymentStatus.DECLINED : PaymentStatus.AUTHORIZED;
        return new Payment(paymentId, orderId, customerId, amount, status);
    }

    public static Payment rehydrate(
            UUID paymentId, UUID orderId, String customerId, Money amount, PaymentStatus status) {
        return new Payment(paymentId, orderId, customerId, amount, status);
    }

    public boolean isRefundable() {
        return status == PaymentStatus.AUTHORIZED || status == PaymentStatus.REFUNDED;
    }

    /** Refunds an authorised payment; refunding a refunded payment changes nothing. */
    public void refund() {
        if (!isRefundable()) {
            throw new IllegalStateException("payment " + paymentId + " is " + status + " and cannot be refunded");
        }
        status = PaymentStatus.REFUNDED;
    }

    public UUID paymentId() {
        return paymentId;
    }

    public UUID orderId() {
        return orderId;
    }

    public String customerId() {
        return customerId;
    }

    public Money amount() {
        return amount;
    }

    public PaymentStatus status() {
        return status;
    }
}
