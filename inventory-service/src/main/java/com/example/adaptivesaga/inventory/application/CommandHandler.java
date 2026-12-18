package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;

/** The business side of a participant: applies one command inside the caller's transaction. */
public interface CommandHandler {

    CommandResult handle(MessageEnvelope command);
}
