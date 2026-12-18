package com.example.adaptivesaga.order.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.Table;
import java.io.Serializable;
import java.util.UUID;

@Entity
@Table(name = "order_line")
@IdClass(OrderLineEntity.Key.class)
class OrderLineEntity {

    @Id
    @Column(name = "order_id")
    UUID orderId;

    @Id
    @Column(name = "line_no")
    short lineNo;

    @Column(name = "sku", nullable = false)
    String sku;

    @Column(name = "quantity", nullable = false)
    int quantity;

    record Key(UUID orderId, short lineNo) implements Serializable {}
}
