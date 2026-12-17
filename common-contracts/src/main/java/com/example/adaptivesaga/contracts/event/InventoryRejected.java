package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Reply: stock could not be reserved (e.g. insufficient stock). */
public record InventoryRejected(UUID orderId, String reasonCode) implements Event {

    public InventoryRejected {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(reasonCode, "reasonCode", 64);
    }
}
