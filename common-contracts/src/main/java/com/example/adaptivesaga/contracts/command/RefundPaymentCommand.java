package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Preconditions;
import com.example.adaptivesaga.contracts.dto.Money;
import java.util.UUID;

/** Payment service: void/refund the authorization (compensates AUTHORIZE_PAYMENT). */
public record RefundPaymentCommand(UUID orderId, Money amount) implements Command {

    public RefundPaymentCommand {
        Preconditions.notNull(orderId, "orderId");
        Preconditions.notNull(amount, "amount");
    }
}
