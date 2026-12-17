package com.example.adaptivesaga.contracts.command;

import com.example.adaptivesaga.contracts.Payload;

/** A request from the orchestrator to one participant. */
public sealed interface Command extends Payload
        permits CreateOrderCommand,
                ApproveOrderCommand,
                CancelOrderCommand,
                ReserveInventoryCommand,
                ReleaseInventoryCommand,
                AuthorizePaymentCommand,
                RefundPaymentCommand {}
