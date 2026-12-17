package com.example.adaptivesaga.contracts.dto;

import com.example.adaptivesaga.contracts.Preconditions;

/** One product line of an order. */
public record OrderLine(String sku, int quantity) {

    public static final int MAX_SKU_LENGTH = 64;

    public OrderLine {
        Preconditions.notBlank(sku, "sku", MAX_SKU_LENGTH);
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity must be positive");
        }
    }
}
