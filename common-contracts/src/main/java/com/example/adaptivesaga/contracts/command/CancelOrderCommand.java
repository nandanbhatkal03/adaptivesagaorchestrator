package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import java.util.UUID;

/** Order service: cancel the order (compensates CREATE_ORDER). */
public record CancelOrderCommand(UUID orderId, String reasonCode) implements Command {

    public CancelOrderCommand {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(reasonCode, "reasonCode", 64);
    }
}
