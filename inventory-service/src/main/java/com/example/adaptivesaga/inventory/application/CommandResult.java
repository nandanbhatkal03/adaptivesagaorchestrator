package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import java.util.Objects;

/**
 * What executing a command produced (ADR-0007 §7). {@link Committed} and {@link Rejected} are business
 * outcomes and are recorded under the idempotency key; {@link Failed} is not, so a retry runs again.
 */
public sealed interface CommandResult {

    Payload reply();

    record Committed(Payload reply) implements CommandResult {
        public Committed {
            Objects.requireNonNull(reply, "reply");
        }
    }

    record Rejected(Payload reply) implements CommandResult {
        public Rejected {
            Objects.requireNonNull(reply, "reply");
        }
    }

    record Failed(OperationFailed reply) implements CommandResult {
        public Failed {
            Objects.requireNonNull(reply, "reply");
        }
    }
}
