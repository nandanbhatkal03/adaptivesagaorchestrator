package com.example.adaptivesaga.orchestrator.recoverypolicy;

import java.util.Objects;

/**
 * The facts of one failed attempt.
 *
 * @param errorCode the participant's reason or error code, or {@code TIMEOUT}
 * @param retryableHint the participant's own opinion ({@code OperationFailed.retryable}); {@code false}
 *     for rejections and timeouts. B0 ignores it.
 */
public record Failure(FailureKind kind, String errorCode, boolean retryableHint, String detail) {

    public Failure {
        Objects.requireNonNull(kind, "kind");
        Objects.requireNonNull(errorCode, "errorCode");
        Objects.requireNonNull(detail, "detail");
    }

    public static Failure timeout() {
        return new Failure(FailureKind.TIMEOUT, "TIMEOUT", false, "no reply within the step timeout");
    }
}
