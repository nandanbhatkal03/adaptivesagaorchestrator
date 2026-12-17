package com.example.adaptivesaga.contracts;

import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.util.UUID;

/**
 * Identifies one business operation at a participant, independently of how many times its command is
 * delivered or retried.
 *
 * <p>The key is <em>derived</em>, never random: {@code sagaId:stepName:action}. Every retry of the same
 * step therefore carries the same key, which is what lets a participant return its recorded result
 * instead of producing a second side effect (ADR-0002, invariant 4). A compensation uses
 * {@link StepAction#COMPENSATE} and so has a key distinct from the forward operation.
 */
public record IdempotencyKey(String value) {

    public static final int MAX_LENGTH = 200;

    public IdempotencyKey {
        Preconditions.notBlank(value, "idempotencyKey", MAX_LENGTH);
    }

    public static IdempotencyKey of(UUID sagaId, StepName stepName, StepAction action) {
        Preconditions.notNull(sagaId, "sagaId");
        Preconditions.notNull(stepName, "stepName");
        Preconditions.notNull(action, "action");
        return new IdempotencyKey(sagaId + ":" + stepName.name() + ":" + action.name());
    }

    @Override
    public String toString() {
        return value;
    }
}
