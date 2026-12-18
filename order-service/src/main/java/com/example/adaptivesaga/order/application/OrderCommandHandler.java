package com.example.adaptivesaga.order.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.ApproveOrderCommand;
import com.example.adaptivesaga.contracts.command.CancelOrderCommand;
import com.example.adaptivesaga.contracts.command.CreateOrderCommand;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.contracts.event.OrderApproved;
import com.example.adaptivesaga.contracts.event.OrderCancelled;
import com.example.adaptivesaga.contracts.event.OrderCreated;
import com.example.adaptivesaga.contracts.event.OrderRejected;
import com.example.adaptivesaga.order.domain.Order;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Order business rules for the three order commands (LLD step table, ADR-0007 §7). */
@Component
public class OrderCommandHandler implements CommandHandler {

    private final OrderRepository orders;

    public OrderCommandHandler(OrderRepository orders) {
        this.orders = orders;
    }

    @Override
    public CommandResult handle(MessageEnvelope command) {
        return switch (command.payload()) {
            case CreateOrderCommand c -> create(c);
            case ApproveOrderCommand c -> approve(c.orderId());
            case CancelOrderCommand c -> cancel(c.orderId());
            default -> throw new IllegalArgumentException("order-service does not handle " + command.type());
        };
    }

    private CommandResult create(CreateOrderCommand c) {
        if (orders.exists(c.orderId())) {
            return new CommandResult.Rejected(new OrderRejected(c.orderId(), "ORDER_EXISTS"));
        }
        orders.insert(Order.place(c.orderId(), c.customerId(), c.lines(), c.total()));
        return new CommandResult.Committed(new OrderCreated(c.orderId()));
    }

    private CommandResult approve(UUID orderId) {
        Optional<Order> order = orders.find(orderId);
        if (order.isEmpty()) {
            return notFound(orderId);
        }
        if (!order.get().canApprove()) {
            return new CommandResult.Failed(new OperationFailed(
                    "ORDER_NOT_APPROVABLE", "order is " + order.get().status(), false));
        }
        order.get().approve();
        orders.updateStatus(order.get());
        return new CommandResult.Committed(new OrderApproved(orderId));
    }

    private CommandResult cancel(UUID orderId) {
        Optional<Order> order = orders.find(orderId);
        if (order.isEmpty()) {
            return notFound(orderId);
        }
        order.get().cancel();
        orders.updateStatus(order.get());
        return new CommandResult.Committed(new OrderCancelled(orderId));
    }

    /** Nothing to act on: the orchestrator only sends these for an order it saw created, so this is an inconsistency. */
    private static CommandResult notFound(UUID orderId) {
        return new CommandResult.Failed(new OperationFailed("ORDER_NOT_FOUND", "no order " + orderId, false));
    }
}
