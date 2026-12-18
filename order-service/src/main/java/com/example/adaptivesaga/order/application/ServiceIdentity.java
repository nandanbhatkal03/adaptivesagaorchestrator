package com.example.adaptivesaga.order.application;

import com.example.adaptivesaga.contracts.enums.Participant;

/** Which participant this service is; decides its command queue and reply routing key. */
public final class ServiceIdentity {

    public static final Participant SELF = Participant.ORDER;

    private ServiceIdentity() {}
}
