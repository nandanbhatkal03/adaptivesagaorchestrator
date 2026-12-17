package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the order request was rejected permanently (business rule). */
public record OrderRejected(UUID orderId, String reasonCode) implements Event {

    public OrderRejected {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(reasonCode, "reasonCode", 64);
    }
}
