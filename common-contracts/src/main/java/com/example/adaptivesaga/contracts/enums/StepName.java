package com.example.adaptivesaga.contracts.enums;

/**
 * Steps of the order Saga, in forward order. The orchestrator's {@code saga-definition} owns the order,
 * compensations and retry semantics; this enum only names the steps on the wire.
 */
public enum StepName {
    CREATE_ORDER,
    RESERVE_INVENTORY,
    AUTHORIZE_PAYMENT,
    APPROVE_ORDER
}
