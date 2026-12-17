package com.example.adaptivesaga.contracts;

/**
 * Body of a {@link MessageEnvelope}. Implemented only by the sealed {@code Command} and {@code Event}
 * hierarchies; {@link com.example.adaptivesaga.contracts.enums.MessageType} maps every implementation
 * to exactly one wire type.
 */
public interface Payload {}
