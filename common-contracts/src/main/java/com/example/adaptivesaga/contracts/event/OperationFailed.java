package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Preconditions;

/** Reply: the participant could not complete the operation for a technical reason. It reports facts only (an error code and whether it believes a retry may succeed); the orchestrator's classifier decides what to do. */
public record OperationFailed(String errorCode, String detail, boolean retryable) implements Event {

    public OperationFailed {
        Preconditions.notBlank(errorCode, "errorCode", 64);
        Preconditions.notNull(detail, "detail");
    }
}
