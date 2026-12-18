package com.example.adaptivesaga.orchestrator.domain;

import com.example.adaptivesaga.contracts.command.ApproveOrderCommand;
import com.example.adaptivesaga.contracts.command.AuthorizePaymentCommand;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.command.RefundPaymentCommand;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.command.ReserveInventoryCommand;
import com.example.adaptivesaga.contracts.enums.MessageType;
import com.example.adaptivesaga.contracts.enums.Participant;
import com.example.adaptivesaga.contracts.enums.StepName;
import com.example.adaptivesaga.orchestrator.domain.StepDefinition.CompensationDefinition;
import java.util.List;
import java.util.Optional;

/**
 * The order Saga, declared once (build prompt §4.4; LLD step table). Steps run in list order and are
 * compensated in reverse order. {@code APPROVE_ORDER} is the final step and is not compensable: once it
 * succeeds the Saga is complete.
 */
public final class OrderSagaDefinition {

    public static final String SAGA_TYPE = "ORDER_SAGA";

    /** Reason code sent with {@code CancelOrderCommand} when the order is cancelled by compensation. */
    public static final String CANCEL_REASON = "SAGA_COMPENSATION";

    private static final List<StepDefinition> STEPS = List.of(
            new StepDefinition(
                    StepName.CREATE_ORDER,
                    Participant.ORDER,
                    d -> new CreateOrderCommand(d.orderId(), d.customerId(), d.lines(), d.total()),
                    MessageType.ORDER_CREATED,
                    MessageType.ORDER_REJECTED,
                    new CompensationDefinition(
                            d -> new CancelOrderCommand(d.orderId(), CANCEL_REASON), MessageType.ORDER_CANCELLED)),
            new StepDefinition(
                    StepName.RESERVE_INVENTORY,
                    Participant.INVENTORY,
                    d -> new ReserveInventoryCommand(d.orderId(), d.lines()),
                    MessageType.INVENTORY_RESERVED,
                    MessageType.INVENTORY_REJECTED,
                    new CompensationDefinition(
                            d -> new ReleaseInventoryCommand(d.orderId()), MessageType.INVENTORY_RELEASED)),
            new StepDefinition(
                    StepName.AUTHORIZE_PAYMENT,
                    Participant.PAYMENT,
                    d -> new AuthorizePaymentCommand(d.orderId(), d.customerId(), d.total()),
                    MessageType.PAYMENT_AUTHORIZED,
                    MessageType.PAYMENT_DECLINED,
                    new CompensationDefinition(
                            d -> new RefundPaymentCommand(d.orderId(), d.total()), MessageType.PAYMENT_REFUNDED)),
            new StepDefinition(
                    StepName.APPROVE_ORDER,
                    Participant.ORDER,
                    d -> new ApproveOrderCommand(d.orderId()),
                    MessageType.ORDER_APPROVED,
                    null,
                    null));

    private OrderSagaDefinition() {}

    public static List<StepDefinition> steps() {
        return STEPS;
    }

    public static StepDefinition step(StepName name) {
        return STEPS.stream()
                .filter(s -> s.name() == name)
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("step not in the order Saga: " + name));
    }

    /** 1-based position of the step in forward order. */
    public static int order(StepName name) {
        return STEPS.indexOf(step(name)) + 1;
    }

    public static Optional<StepDefinition> next(StepName name) {
        int index = STEPS.indexOf(step(name));
        return index + 1 < STEPS.size() ? Optional.of(STEPS.get(index + 1)) : Optional.empty();
    }
}
