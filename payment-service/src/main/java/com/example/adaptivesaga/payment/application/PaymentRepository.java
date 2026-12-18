package com.example.adaptivesaga.payment.application;

import com.example.adaptivesaga.payment.domain.Payment;
import java.util.Optional;
import java.util.UUID;

public interface PaymentRepository {

    Optional<Payment> findByOrder(UUID orderId);

    void insert(Payment payment);

    void updateStatus(Payment payment);
}
