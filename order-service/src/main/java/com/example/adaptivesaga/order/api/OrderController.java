package com.example.adaptivesaga.order.api;

import com.example.adaptivesaga.order.application.OrderQueries;
import com.example.adaptivesaga.order.application.OrderView;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** {@code GET /api/orders/{orderId}} (blueprint §11.5), reached through the gateway. */
@RestController
class OrderController {

    private final OrderQueries orders;

    OrderController(OrderQueries orders) {
        this.orders = orders;
    }

    @GetMapping("/api/orders/{orderId}")
    OrderView order(@PathVariable UUID orderId) {
        return orders.view(orderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no order " + orderId));
    }
}
