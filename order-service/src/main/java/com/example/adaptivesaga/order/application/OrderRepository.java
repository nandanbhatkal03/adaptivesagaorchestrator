package com.example.adaptivesaga.order.application;

import com.example.adaptivesaga.order.domain.Order;
import java.util.Optional;
import java.util.UUID;

public interface OrderRepository {

    Optional<Order> find(UUID orderId);

    boolean exists(UUID orderId);

    void insert(Order order);

    void updateStatus(Order order);
}
