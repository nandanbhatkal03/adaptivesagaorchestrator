package com.example.adaptivesaga.payment.persistence;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.payment.application.PaymentRepository;
import com.example.adaptivesaga.payment.domain.Payment;
import com.example.adaptivesaga.payment.domain.PaymentStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** JPA adapter; entities never leave this package. */
@Repository
class JpaPaymentRepository implements PaymentRepository {

    @PersistenceContext
    private EntityManager em;

    private final Clock clock;

    JpaPaymentRepository(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Optional<Payment> findByOrder(UUID orderId) {
        return em.createQuery("select p from PaymentEntity p where p.orderId = :id", PaymentEntity.class)
                .setParameter("id", orderId)
                .getResultStream()
                .findFirst()
                .map(p -> Payment.rehydrate(
                        p.paymentId,
                        p.orderId,
                        p.customerId,
                        new Money(p.amount, p.currency),
                        PaymentStatus.valueOf(p.status)));
    }

    @Override
    public void insert(Payment payment) {
        PaymentEntity e = new PaymentEntity();
        e.paymentId = payment.paymentId();
        e.orderId = payment.orderId();
        e.customerId = payment.customerId();
        e.amount = payment.amount().amount();
        e.currency = payment.amount().currency();
        e.status = payment.status().name();
        e.createdAt = clock.instant();
        e.updatedAt = e.createdAt;
        em.persist(e);
    }

    @Override
    public void updateStatus(Payment payment) {
        PaymentEntity e = em.find(PaymentEntity.class, payment.paymentId());
        e.status = payment.status().name();
        e.updatedAt = clock.instant();
    }
}
