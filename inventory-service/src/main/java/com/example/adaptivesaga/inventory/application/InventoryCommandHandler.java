package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.contracts.MessageEnvelope;
import com.example.adaptivesaga.contracts.command.ReleaseInventoryCommand;
import com.example.adaptivesaga.contracts.command.ReserveInventoryCommand;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.contracts.event.InventoryRejected;
import com.example.adaptivesaga.contracts.event.InventoryReleased;
import com.example.adaptivesaga.contracts.event.InventoryReserved;
import com.example.adaptivesaga.contracts.event.OperationFailed;
import com.example.adaptivesaga.inventory.domain.Reservation;
import com.example.adaptivesaga.inventory.domain.StockLevel;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Component;

/** Reserve and release stock (LLD step table, ADR-0007 §7). */
@Component
public class InventoryCommandHandler implements CommandHandler {

    private final InventoryRepository inventory;

    public InventoryCommandHandler(InventoryRepository inventory) {
        this.inventory = inventory;
    }

    @Override
    public CommandResult handle(MessageEnvelope command) {
        return switch (command.payload()) {
            case ReserveInventoryCommand c -> reserve(c);
            case ReleaseInventoryCommand c -> release(c.orderId());
            default -> throw new IllegalArgumentException("inventory-service does not handle " + command.type());
        };
    }

    private CommandResult reserve(ReserveInventoryCommand c) {
        if (inventory.findReservation(c.orderId()).isPresent()) {
            return new CommandResult.Rejected(new InventoryRejected(c.orderId(), "ALREADY_RESERVED"));
        }
        Map<String, StockLevel> stock =
                inventory.lockStock(c.lines().stream().map(OrderLine::sku).toList());
        Optional<String> rejection = Reservation.tryReserve(c.lines(), stock);
        if (rejection.isPresent()) {
            return new CommandResult.Rejected(new InventoryRejected(c.orderId(), rejection.get()));
        }
        Reservation reservation = Reservation.reserved(UUID.randomUUID(), c.orderId(), c.lines());
        inventory.saveStock(stock.values());
        inventory.insertReservation(reservation);
        return new CommandResult.Committed(new InventoryReserved(c.orderId(), reservation.reservationId()));
    }

    private CommandResult release(UUID orderId) {
        Optional<Reservation> found = inventory.findReservation(orderId);
        if (found.isEmpty()) {
            return new CommandResult.Failed(
                    new OperationFailed("RESERVATION_NOT_FOUND", "no reservation for order " + orderId, false));
        }
        Reservation reservation = found.get();
        Map<String, StockLevel> stock = inventory.lockStock(
                reservation.lines().stream().map(OrderLine::sku).toList());
        reservation.release(stock);
        inventory.saveStock(stock.values());
        inventory.markReleased(reservation);
        return new CommandResult.Committed(new InventoryReleased(orderId));
    }
}
