package com.example.adaptivesaga.orchestrator.recoverypolicy;

/** Actions a policy may choose (build prompt §5.4). B0 uses only RETRY, COMPENSATE and ESCALATE. */
public enum RecoveryAction {
    RETRY,
    DEFER,
    VERIFY_OUTCOME,
    COMPENSATE,
    ESCALATE,
    IGNORE_DUPLICATE
}
