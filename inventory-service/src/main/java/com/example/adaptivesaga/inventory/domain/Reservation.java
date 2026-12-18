package com.example.adaptivesaga.inventory.domain;

import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;

/** Stock held for one order (at most one per order). Released by the Saga's compensation. */
public final class Reservation {

    private final UUID reservationId;
    private final UUID orderId;
    private final List<OrderLine> lines;
    private ReservationStatus status;

    private Reservation(UUID reservationId, UUID orderId, List<OrderLine> lines, ReservationStatus status) {
        this.reservationId = Objects.requireNonNull(reservationId, "reservationId");
        this.orderId = Objects.requireNonNull(orderId, "orderId");
        this.lines = List.copyOf(lines);
        this.status = Objects.requireNonNull(status, "status");
    }

    public static Reservation rehydrate(
            UUID reservationId, UUID orderId, List<OrderLine> lines, ReservationStatus status) {
        return new Reservation(reservationId, orderId, lines, status);
    }

    /**
     * Reserves every line or nothing.
     *
     * @param stock the current levels of the order's SKUs (missing key = unknown SKU)
     * @return the rejection reason, or empty if the reservation was made (stock levels updated)
     */
    public static Optional<String> tryReserve(List<OrderLine> lines, Map<String, StockLevel> stock) {
        if (lines.stream().map(OrderLine::sku).distinct().count() != lines.size()) {
            return Optional.of("DUPLICATE_SKU");
        }
        for (OrderLine line : lines) {
            StockLevel level = stock.get(line.sku());
            if (level == null) {
                return Optional.of("UNKNOWN_SKU");
            }
            if (!level.canReserve(line.quantity())) {
                return Optional.of("INSUFFICIENT_STOCK");
            }
        }
        lines.forEach(line -> stock.get(line.sku()).reserve(line.quantity()));
        return Optional.empty();
    }

    public static Reservation reserved(UUID reservationId, UUID orderId, List<OrderLine> lines) {
        return new Reservation(reservationId, orderId, lines, ReservationStatus.RESERVED);
    }

    /** Returns the held stock. Releasing a released reservation changes nothing. */
    public void release(Map<String, StockLevel> stock) {
        if (status == ReservationStatus.RELEASED) {
            return;
        }
        lines.forEach(line -> stock.get(line.sku()).release(line.quantity()));
        status = ReservationStatus.RELEASED;
    }

    public UUID reservationId() {
        return reservationId;
    }

    public UUID orderId() {
        return orderId;
    }

    public List<OrderLine> lines() {
        return lines;
    }

    public ReservationStatus status() {
        return status;
    }
}
