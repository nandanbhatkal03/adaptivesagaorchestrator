package com.example.adaptivesaga.order.application;

import java.util.Optional;
import java.util.UUID;

public interface OrderQueries {

    Optional<OrderView> view(UUID orderId);
}
