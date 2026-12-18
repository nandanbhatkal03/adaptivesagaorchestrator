package com.example.adaptivesaga.orchestrator.application;

import java.util.Objects;

/** Whether a reply changed the Saga or was rejected as stale, late or unexpected (T11). */
public record ReplyOutcome(boolean applied, String reason) {

    public ReplyOutcome {
        Objects.requireNonNull(reason, "reason");
    }

    public static ReplyOutcome applied(String reason) {
        return new ReplyOutcome(true, reason);
    }

    public static ReplyOutcome stale(String reason) {
        return new ReplyOutcome(false, reason);
    }
}
