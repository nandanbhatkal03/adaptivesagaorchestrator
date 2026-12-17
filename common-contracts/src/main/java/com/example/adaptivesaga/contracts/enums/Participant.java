package com.example.adaptivesaga.contracts.enums;

/** Participant services in the order Saga. Shipping and Notification are added in M8 only if approved. */
public enum Participant {
    ORDER("order"),
    INVENTORY("inventory"),
    PAYMENT("payment");

    private final String id;

    Participant(String id) {
        this.id = id;
    }

    public String id() {
        return id;
    }

    public String commandQueue() {
        return id + ".commands";
    }

    public String commandRoutingKey() {
        return id + ".command";
    }

    public String replyRoutingKey() {
        return "reply." + id;
    }
}
