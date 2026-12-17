package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the simulated payment was authorized. */
public record PaymentAuthorized(UUID orderId, UUID paymentId) implements Event {

    public PaymentAuthorized {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notNull(paymentId, "paymentId");
    }
}
