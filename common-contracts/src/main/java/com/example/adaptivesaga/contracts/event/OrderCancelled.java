package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the order was cancelled. */
public record OrderCancelled(UUID orderId) implements Event {

    public OrderCancelled {
        Preconditions.notNull(orderId, "orderId");
    }
}
