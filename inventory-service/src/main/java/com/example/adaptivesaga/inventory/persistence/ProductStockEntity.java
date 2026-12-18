package com.example.adaptivesaga.inventory.persistence;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

@Entity
@Table(name = "product_stock")
class ProductStockEntity {

    @Id
    @Column(name = "sku")
    String sku;

    @Column(name = "available", nullable = false)
    int available;

    @Column(name = "reserved", nullable = false)
    int reserved;

    @Version
    @Column(name = "version", nullable = false)
    Long version;
}
