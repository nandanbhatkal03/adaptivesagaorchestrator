package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.List;
import java.util.UUID;

/** Order service: create a pending order. */
public record CreateOrderCommand(UUID orderId, String customerId, List<OrderLine> lines, Money total)
        implements Command {

    public CreateOrderCommand {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(customerId, "customerId", 64);
        lines = Preconditions.notEmpty(lines, "lines");
        Preconditions.notNull(total, "total");
    }
}
