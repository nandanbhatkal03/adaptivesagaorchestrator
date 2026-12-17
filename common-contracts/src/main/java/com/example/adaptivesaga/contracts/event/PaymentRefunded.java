package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the authorization was voided/refunded. */
public record PaymentRefunded(UUID orderId, UUID paymentId) implements Event {

    public PaymentRefunded {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notNull(paymentId, "paymentId");
    }
}
