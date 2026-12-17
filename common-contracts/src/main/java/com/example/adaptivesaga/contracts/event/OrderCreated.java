package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the order was created. */
public record OrderCreated(UUID orderId) implements Event {

    public OrderCreated {
        Preconditions.notNull(orderId, "orderId");
    }
}
