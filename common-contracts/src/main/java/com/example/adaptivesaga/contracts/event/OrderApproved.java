package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the order was approved. */
public record OrderApproved(UUID orderId) implements Event {

    public OrderApproved {
        Preconditions.notNull(orderId, "orderId");
    }
}
