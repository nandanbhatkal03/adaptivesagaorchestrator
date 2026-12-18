package com.example.adaptivesaga.inventory.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "stock_reservation")
class StockReservationEntity {

    @Id
    @Column(name = "reservation_id")
    UUID reservationId;

    @Column(name = "order_id", nullable = false, unique = true)
    UUID orderId;

    @Column(name = "status", nullable = false)
    String status;

    @Column(name = "created_at", nullable = false)
    Instant createdAt;

    @Column(name = "released_at")
    Instant releasedAt;
}
