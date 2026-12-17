package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Inventory service: release the order's reservation (compensates RESERVE_INVENTORY). */
public record ReleaseInventoryCommand(UUID orderId) implements Command {

    public ReleaseInventoryCommand {
        Preconditions.notNull(orderId, "orderId");
    }
}
