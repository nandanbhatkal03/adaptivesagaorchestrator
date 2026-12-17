package com.example.adaptivesaga.contracts.enums;

import com.example.adaptivesaga.contracts.Payload;
import com.example.adaptivesaga.contracts.command.ApproveOrderCommand;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.command.ReserveInventoryCommand;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.InventoryReleased;
import com.example.adaptivesaga.contracts.event.InventoryReserved;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.OrderApproved;
import com.example.adaptivesaga.contracts.event.OrderCancelled;
import com.example.adaptivesaga.contracts.event.OrderCreated;
import com.example.adaptivesaga.contracts.event.OrderRejected;
import com.example.adaptivesaga.contracts.event.PaymentAuthorized;
import com.example.adaptivesaga.contracts.event.PaymentDeclined;
import com.example.adaptivesaga.contracts.event.PaymentRefunded;
import java.util.Optional;

/** Wire name of every message. Each constant maps to exactly one payload record (checked by tests). */
public enum MessageType {
    // Commands, with the participant that executes them.
    CREATE_ORDER(CreateOrderCommand.class, Participant.ORDER),
    APPROVE_ORDER(ApproveOrderCommand.class, Participant.ORDER),
    CANCEL_ORDER(CancelOrderCommand.class, Participant.ORDER),
    RESERVE_INVENTORY(ReserveInventoryCommand.class, Participant.INVENTORY),
    RELEASE_INVENTORY(ReleaseInventoryCommand.class, Participant.INVENTORY),
    AUTHORIZE_PAYMENT(AuthorizePaymentCommand.class, Participant.PAYMENT),
    REFUND_PAYMENT(RefundPaymentCommand.class, Participant.PAYMENT),

    // Events (replies).
    ORDER_CREATED(OrderCreated.class, null),
    ORDER_REJECTED(OrderRejected.class, null),
    ORDER_APPROVED(OrderApproved.class, null),
    ORDER_CANCELLED(OrderCancelled.class, null),
    INVENTORY_RESERVED(InventoryReserved.class, null),
    INVENTORY_REJECTED(InventoryRejected.class, null),
    INVENTORY_RELEASED(InventoryReleased.class, null),
    PAYMENT_AUTHORIZED(PaymentAuthorized.class, null),
    PAYMENT_DECLINED(PaymentDeclined.class, null),
    PAYMENT_REFUNDED(PaymentRefunded.class, null),
    OPERATION_FAILED(OperationFailed.class, null);

    private final Class<? extends Payload> payloadType;
    private final Participant target;

    MessageType(Class<? extends Payload> payloadType, Participant target) {
        this.payloadType = payloadType;
        this.target = target;
    }

    public Class<? extends Payload> payloadType() {
        return payloadType;
    }

    public MessageKind kind() {
        return target != null ? MessageKind.COMMAND : MessageKind.EVENT;
    }

    /** The participant that executes a command; empty for events. */
    public Optional<Participant> target() {
        return Optional.ofNullable(target);
    }

    public static MessageType forPayload(Payload payload) {
        for (MessageType type : values()) {
            if (type.payloadType == payload.getClass()) {
                return type;
            }
        }
        throw new IllegalArgumentException(
                "no message type for payload " + payload.getClass().getName());
    }
}
