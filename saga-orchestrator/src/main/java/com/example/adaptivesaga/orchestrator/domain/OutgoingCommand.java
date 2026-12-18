package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.IdempotencyKey;
import com.example.adaptivesaga.contracts.command.Command;
import com.example.adaptivesaga.contracts.enums.Participant;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
import java.util.Objects;
import java.util.UUID;

/**
 * A command the Saga decided to send; the application writes it to the outbox in the same transaction.
 *
 * @param stepId the step execution (forward) or compensation execution that the command belongs to
 */
public record OutgoingCommand(
        UUID messageId,
        UUID stepId,
        StepName stepName,
        StepAction action,
        IdempotencyKey idempotencyKey,
        Participant participant,
        Command command) {

    public OutgoingCommand {
        Objects.requireNonNull(messageId, "messageId");
        Objects.requireNonNull(stepId, "stepId");
        Objects.requireNonNull(stepName, "stepName");
        Objects.requireNonNull(action, "action");
        Objects.requireNonNull(idempotencyKey, "idempotencyKey");
        Objects.requireNonNull(participant, "participant");
        Objects.requireNonNull(command, "command");
    }
}
