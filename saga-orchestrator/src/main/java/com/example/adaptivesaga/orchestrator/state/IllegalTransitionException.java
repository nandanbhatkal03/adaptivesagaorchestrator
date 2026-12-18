package com.example.adaptivesaga.orchestrator.state;

/** A transition that is not in {@code state-machine.mmd}; it is rejected and never applied (ADR-0003). */
public final class IllegalTransitionException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public IllegalTransitionException(String message) {
        super(message);
    }
}
