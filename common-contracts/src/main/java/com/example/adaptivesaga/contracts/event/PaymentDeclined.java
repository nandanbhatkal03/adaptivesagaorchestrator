package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the simulated payment was declined (business rule). */
public record PaymentDeclined(UUID orderId, String reasonCode) implements Event {

    public PaymentDeclined {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(reasonCode, "reasonCode", 64);
    }
}
