package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: stock was reserved. */
public record InventoryReserved(UUID orderId, UUID reservationId) implements Event {

    public InventoryReserved {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notNull(reservationId, "reservationId");
    }
}
