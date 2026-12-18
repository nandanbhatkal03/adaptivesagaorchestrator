package com.example.adaptivesaga.inventory.application;

import com.example.adaptivesaga.inventory.domain.Reservation;
import com.example.adaptivesaga.inventory.domain.StockLevel;
import java.util.Collection;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

public interface InventoryRepository {

    /**
     * Loads and locks the stock rows of the given SKUs in SKU order (so concurrent orders cannot deadlock).
     * Unknown SKUs are absent from the map.
     */
    Map<String, StockLevel> lockStock(Collection<String> skus);

    void saveStock(Collection<StockLevel> levels);

    Optional<Reservation> findReservation(UUID orderId);

    void insertReservation(Reservation reservation);

    void markReleased(Reservation reservation);
}
