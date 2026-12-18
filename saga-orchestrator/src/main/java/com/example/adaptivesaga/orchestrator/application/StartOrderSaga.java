package com.example.adaptivesaga.orchestrator.application;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import java.util.List;

/** Input of the "start an order Saga" use case. */
public record StartOrderSaga(String customerId, List<OrderLine> lines, Money total) {}
