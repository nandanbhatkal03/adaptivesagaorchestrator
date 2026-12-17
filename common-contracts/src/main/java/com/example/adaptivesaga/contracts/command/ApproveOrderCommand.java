package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Order service: mark the order approved (final forward step). */
public record ApproveOrderCommand(UUID orderId) implements Command {

    public ApproveOrderCommand {
        Preconditions.notNull(orderId, "orderId");
    }
}
