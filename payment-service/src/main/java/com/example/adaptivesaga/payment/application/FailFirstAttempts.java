package com.example.adaptivesaga.payment.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fails the first {@code failures} attempts of every authorisation whose customer ID starts with
 * {@code customerPrefix}, counted per idempotency key in memory. A restart resets the counters; this hook is
 * for deterministic tests, not for experiments (M6 adds the full fault profile).
 */
public final class FailFirstAttempts implements TransientFaults {

    private final String customerPrefix;
    private final int failures;
    private final Map<String, Integer> attempts = new ConcurrentHashMap<>();

    public FailFirstAttempts(String customerPrefix, int failures) {
        this.customerPrefix = Objects.requireNonNull(customerPrefix, "customerPrefix");
        if (customerPrefix.isBlank() || failures < 0) {
            throw new IllegalArgumentException("need a non-blank prefix and failures >= 0");
        }
        this.failures = failures;
    }

    @Override
    public boolean shouldFail(MessageEnvelope command) {
        if (!(command.payload() instanceof AuthorizePaymentCommand c)
                || !c.customerId().startsWith(customerPrefix)) {
            return false;
        }
        int attempt = attempts.merge(command.idempotencyKey().value(), 1, Integer::sum);
        return attempt <= failures;
    }
}
