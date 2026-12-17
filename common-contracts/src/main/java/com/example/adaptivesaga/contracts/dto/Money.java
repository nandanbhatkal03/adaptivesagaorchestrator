package com.example.adaptivesaga.contracts.dto;

import com.example.adaptivesaga.contracts.Preconditions;
import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * A non-negative amount in an ISO-4217 currency. The amount is normalised to exactly two decimal places,
 * so that equality does not depend on how the number was written ({@code 59.9} equals {@code 59.90}).
 * Amounts with more than two significant decimals are rejected rather than rounded.
 */
public record Money(BigDecimal amount, String currency) {

    public static final int SCALE = 2;

    public Money {
        Preconditions.notNull(amount, "amount");
        Preconditions.notNull(currency, "currency");
        if (amount.signum() < 0) {
            throw new IllegalArgumentException("amount must not be negative");
        }
        if (amount.stripTrailingZeros().scale() > SCALE) {
            throw new IllegalArgumentException("amount must have at most two decimal places");
        }
        if (!currency.matches("[A-Z]{3}")) {
            throw new IllegalArgumentException("currency must be a three-letter ISO-4217 code");
        }
        amount = amount.setScale(SCALE, RoundingMode.UNNECESSARY);
    }
}
