package com.example.adaptivesaga.contracts.codec;

/**
 * The bytes are not a valid message of a known schema. Consumers must not retry such a message: they
 * reject it to the dead-letter queue, and the orchestrator classifies it as {@code UNKNOWN}.
 */
public class MalformedMessageException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public MalformedMessageException(String message) {
        super(message);
    }

    public MalformedMessageException(String message, Throwable cause) {
        super(message, cause);
    }
}
