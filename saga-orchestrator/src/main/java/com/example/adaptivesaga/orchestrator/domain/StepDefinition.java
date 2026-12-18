package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.command.Command;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.Participant;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

/**
 * One step of a Saga: who executes it, which command it sends, which replies mean success or business
 * rejection, and how it is compensated (if at all).
 *
 * @param rejection reply type meaning "rejected by a business rule"; {@code null} if the step cannot be
 *     rejected (it can still fail with {@code OPERATION_FAILED})
 * @param compensation {@code null} if the step is not compensable
 */
public record StepDefinition(
        StepName name,
        Participant participant,
        Function<OrderSagaData, Command> command,
        MessageType success,
        MessageType rejection,
        CompensationDefinition compensation) {

    public StepDefinition {
        Objects.requireNonNull(name, "name");
        Objects.requireNonNull(participant, "participant");
        Objects.requireNonNull(command, "command");
        Objects.requireNonNull(success, "success");
    }

    public Optional<CompensationDefinition> compensationDefinition() {
        return Optional.ofNullable(compensation);
    }

    /** How a compensable step is undone: a new business operation, not a rollback (blueprint §2.3). */
    public record CompensationDefinition(Function<OrderSagaData, Command> command, MessageType success) {

        public CompensationDefinition {
            Objects.requireNonNull(command, "command");
            Objects.requireNonNull(success, "success");
        }
    }
}
