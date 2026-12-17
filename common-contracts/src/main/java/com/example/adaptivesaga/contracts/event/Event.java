package com.example.adaptivesaga.contracts.event;

import com.example.adaptivesaga.contracts.Payload;

/** A participant's reply to a command. */
public sealed interface Event extends Payload
        permits OrderCreated,
                OrderRejected,
                OrderApproved,
                OrderCancelled,
                InventoryReserved,
                InventoryRejected,
                InventoryReleased,
                PaymentAuthorized,
                PaymentDeclined,
                PaymentRefunded,
                OperationFailed {}
