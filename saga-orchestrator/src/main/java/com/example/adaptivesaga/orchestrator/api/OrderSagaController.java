package com.example.adaptivesaga.orchestrator.api;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.orchestrator.application.SagaQueryService;
import com.example.adaptivesaga.orchestrator.application.SagaService;
import com.example.adaptivesaga.orchestrator.application.SagaView;
import com.example.adaptivesaga.orchestrator.application.StartOrderSaga;
import com.example.adaptivesaga.orchestrator.application.StartedSaga;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

/** Public Saga API, reached through the gateway (blueprint §11.5). Errors are RFC 7807 problem details. */
@RestController
class OrderSagaController {

    private final SagaService sagas;
    private final SagaQueryService queries;

    OrderSagaController(SagaService sagas, SagaQueryService queries) {
        this.sagas = sagas;
        this.queries = queries;
    }

    @PostMapping("/api/orders")
    ResponseEntity<StartOrderResponse> startOrder(@Valid @RequestBody StartOrderRequest request) {
        List<OrderLine> lines = request.lines().stream()
                .map(l -> new OrderLine(l.sku(), l.quantity()))
                .toList();
        if (new HashSet<>(lines.stream().map(OrderLine::sku).toList()).size() != lines.size()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "each SKU may appear only once per order");
        }
        Money total = new Money(request.total().amount(), request.total().currency());
        StartedSaga started = sagas.start(new StartOrderSaga(request.customerId(), lines, total));
        String sagaUrl = "/api/sagas/" + started.sagaId();
        return ResponseEntity.accepted()
                .location(URI.create(sagaUrl))
                .body(new StartOrderResponse(
                        started.sagaId(),
                        started.orderId(),
                        started.status().name(),
                        sagaUrl,
                        "/api/orders/" + started.orderId()));
    }

    @GetMapping("/api/sagas/{sagaId}")
    SagaView saga(@PathVariable UUID sagaId) {
        return queries.find(sagaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "no saga " + sagaId));
    }
}
