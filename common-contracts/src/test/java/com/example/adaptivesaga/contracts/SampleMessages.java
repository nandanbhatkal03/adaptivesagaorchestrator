package com.example.adaptivesaga.contracts;

import com.example.adaptivesaga.contracts.command.ApproveOrderCommand;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.command.ReserveInventoryCommand;
import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.enums.MessageKind;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.StepAction;
import com.example.adaptivesaga.contracts.enums.StepName;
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
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/** One valid sample payload per {@link MessageType}, with fixed IDs so tests are deterministic. */
public final class SampleMessages {

    public static final UUID SAGA_ID = UUID.fromString("11111111-1111-4111-8111-111111111111");
    public static final UUID STEP_ID = UUID.fromString("22222222-2222-4222-8222-222222222222");
    public static final UUID CORRELATION_ID = UUID.fromString("33333333-3333-4333-8333-333333333333");
    public static final UUID MESSAGE_ID = UUID.fromString("44444444-4444-4444-8444-444444444444");
    public static final UUID ORDER_ID = UUID.fromString("55555555-5555-4555-8555-555555555555");
    public static final UUID CAUSATION_ID = UUID.fromString("77777777-7777-4777-8777-777777777777");
    public static final UUID OTHER_ID = UUID.fromString("66666666-6666-4666-8666-666666666666");
    public static final Instant OCCURRED_AT = Instant.parse("2026-12-17T10:15:30.123Z");

    private static final Money TOTAL = new Money(new BigDecimal("59.90"), "EUR");
    private static final List<OrderLine> LINES = List.of(new OrderLine("SKU-1", 2), new OrderLine("SKU-2", 1));

    private SampleMessages() {}

    public static Payload payloadFor(MessageType type) {
        return switch (type) {
            case CREATE_ORDER -> new CreateOrderCommand(ORDER_ID, "customer-7", LINES, TOTAL);
            case APPROVE_ORDER -> new ApproveOrderCommand(ORDER_ID);
            case CANCEL_ORDER -> new CancelOrderCommand(ORDER_ID, "PAYMENT_DECLINED");
            case RESERVE_INVENTORY -> new ReserveInventoryCommand(ORDER_ID, LINES);
            case RELEASE_INVENTORY -> new ReleaseInventoryCommand(ORDER_ID);
            case AUTHORIZE_PAYMENT -> new AuthorizePaymentCommand(ORDER_ID, "customer-7", TOTAL);
            case REFUND_PAYMENT -> new RefundPaymentCommand(ORDER_ID, TOTAL);
            case ORDER_CREATED -> new OrderCreated(ORDER_ID);
            case ORDER_REJECTED -> new OrderRejected(ORDER_ID, "INVALID_ORDER");
            case ORDER_APPROVED -> new OrderApproved(ORDER_ID);
            case ORDER_CANCELLED -> new OrderCancelled(ORDER_ID);
            case INVENTORY_RESERVED -> new InventoryReserved(ORDER_ID, OTHER_ID);
            case INVENTORY_REJECTED -> new InventoryRejected(ORDER_ID, "INSUFFICIENT_STOCK");
            case INVENTORY_RELEASED -> new InventoryReleased(ORDER_ID);
            case PAYMENT_AUTHORIZED -> new PaymentAuthorized(ORDER_ID, OTHER_ID);
            case PAYMENT_DECLINED -> new PaymentDeclined(ORDER_ID, "CARD_DECLINED");
            case PAYMENT_REFUNDED -> new PaymentRefunded(ORDER_ID, OTHER_ID);
            case OPERATION_FAILED -> new OperationFailed("DB_UNAVAILABLE", "connection refused", true);
        };
    }

    public static MessageEnvelope envelopeFor(MessageType type) {
        return new MessageEnvelope(
                MESSAGE_ID,
                SAGA_ID,
                STEP_ID,
                StepName.RESERVE_INVENTORY,
                CORRELATION_ID,
                type.kind() == MessageKind.EVENT ? CAUSATION_ID : null,
                IdempotencyKey.of(SAGA_ID, StepName.RESERVE_INVENTORY, StepAction.EXECUTE),
                type,
                MessageEnvelope.CURRENT_SCHEMA_VERSION,
                OCCURRED_AT,
                payloadFor(type));
    }
}
