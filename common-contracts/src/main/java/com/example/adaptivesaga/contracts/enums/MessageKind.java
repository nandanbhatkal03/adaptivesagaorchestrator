package com.example.adaptivesaga.contracts.enums;

/** Commands flow from the orchestrator to a participant; events flow back as replies. */
public enum MessageKind {
    COMMAND,
    EVENT
}
