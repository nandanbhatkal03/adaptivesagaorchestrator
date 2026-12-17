package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import com.example.adaptivesaga.contracts.dto.Money;
import java.util.UUID;

/** Payment service: authorize a simulated payment. */
public record AuthorizePaymentCommand(UUID orderId, String customerId, Money amount) implements Command {

    public AuthorizePaymentCommand {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notBlank(customerId, "customerId", 64);
        Preconditions.notNull(amount, "amount");
    }
}
