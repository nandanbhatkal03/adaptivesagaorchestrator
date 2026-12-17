package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: the reservation was released. */
public record InventoryReleased(UUID orderId) implements Event {

    public InventoryReleased {
        Preconditions.notNull(orderId, "orderId");
    }
}
