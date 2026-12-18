package com.example.adaptivesaga.inventory.domain;

import java.util.Objects;

/** Available and reserved quantity of one SKU. Neither can become negative (also a DB CHECK, T10). */
public final class StockLevel {

    private final String sku;
    private int available;
    private int reserved;

    public StockLevel(String sku, int available, int reserved) {
        this.sku = Objects.requireNonNull(sku, "sku");
        if (available < 0 || reserved < 0) {
            throw new IllegalArgumentException("stock quantities must not be negative");
        }
        this.available = available;
        this.reserved = reserved;
    }

    public boolean canReserve(int quantity) {
        return quantity > 0 && available >= quantity;
    }

    public void reserve(int quantity) {
        if (!canReserve(quantity)) {
            throw new IllegalStateException(
                    "cannot reserve " + quantity + " of " + sku + " (available " + available + ")");
        }
        available -= quantity;
        reserved += quantity;
    }

    public void release(int quantity) {
        if (quantity <= 0 || reserved < quantity) {
            throw new IllegalStateException(
                    "cannot release " + quantity + " of " + sku + " (reserved " + reserved + ")");
        }
        reserved -= quantity;
        available += quantity;
    }

    public String sku() {
        return sku;
    }

    public int available() {
        return available;
    }

    public int reserved() {
        return reserved;
    }
}
