package com.example.adaptivesaga.inventory.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "reservation_line")
@IdClass(ReservationLineEntity.Key.class)
class ReservationLineEntity {

    @Id
    @Column(name = "reservation_id")
    UUID reservationId;

    @Id
    @Column(name = "sku")
    String sku;

    @Column(name = "quantity", nullable = false)
    int quantity;

    record Key(UUID reservationId, String sku) implements Serializable {}
}
