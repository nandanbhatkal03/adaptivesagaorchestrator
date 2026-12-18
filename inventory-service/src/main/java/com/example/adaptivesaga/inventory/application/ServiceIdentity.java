package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.enums.Participant;

/** Which participant this service is; decides its command queue and reply routing key. */
public final class ServiceIdentity {

    public static final Participant SELF = Participant.INVENTORY;

    private ServiceIdentity() {}
}
