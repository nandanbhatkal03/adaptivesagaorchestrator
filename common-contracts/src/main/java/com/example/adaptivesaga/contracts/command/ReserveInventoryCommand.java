package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.List;
import java.util.UUID;

/** Inventory service: reserve stock for every line or none. */
public record ReserveInventoryCommand(UUID orderId, List<OrderLine> lines) implements Command {

    public ReserveInventoryCommand {
        Preconditions.notNull(orderId, "orderId");
        lines = Preconditions.notEmpty(lines, "lines");
    }
}
