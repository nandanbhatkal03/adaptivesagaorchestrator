package com.example.adaptivesaga.order.persistence;

import com.example.adaptivesaga.contracts.dto.Money;
import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.order.application.OrderQueries;
import com.example.adaptivesaga.order.application.OrderRepository;
import com.example.adaptivesaga.order.application.OrderView;
import com.example.adaptivesaga.order.domain.Order;
import com.example.adaptivesaga.order.domain.OrderStatus;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** JPA adapter; entities never leave this package. */
@Repository
class JpaOrderRepository implements OrderRepository, OrderQueries {

    @PersistenceContext
    private EntityManager em;

    private final Clock clock;

    JpaOrderRepository(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Optional<Order> find(UUID orderId) {
        OrderEntity e = em.find(OrderEntity.class, orderId);
        if (e == null) {
            return Optional.empty();
        }
        List<OrderLine> lines = lines(orderId).stream()
                .map(l -> new OrderLine(l.sku, l.quantity))
                .toList();
        return Optional.of(Order.rehydrate(
                e.orderId, e.customerId, lines, new Money(e.totalAmount, e.currency), OrderStatus.valueOf(e.status)));
    }

    @Override
    public boolean exists(UUID orderId) {
        return em.find(OrderEntity.class, orderId) != null;
    }

    @Override
    public void insert(Order order) {
        OrderEntity e = new OrderEntity();
        e.orderId = order.orderId();
        e.customerId = order.customerId();
        e.status = order.status().name();
        e.totalAmount = order.total().amount();
        e.currency = order.total().currency();
        e.createdAt = clock.instant();
        e.updatedAt = e.createdAt;
        em.persist(e);
        short lineNo = 1;
        for (OrderLine line : order.lines()) {
            OrderLineEntity l = new OrderLineEntity();
            l.orderId = order.orderId();
            l.lineNo = lineNo++;
            l.sku = line.sku();
            l.quantity = line.quantity();
            em.persist(l);
        }
    }

    @Override
    public void updateStatus(Order order) {
        OrderEntity e = em.find(OrderEntity.class, order.orderId());
        e.status = order.status().name();
        e.updatedAt = clock.instant();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OrderView> view(UUID orderId) {
        OrderEntity e = em.find(OrderEntity.class, orderId);
        if (e == null) {
            return Optional.empty();
        }
        List<OrderView.Line> lines = lines(orderId).stream()
                .map(l -> new OrderView.Line(l.sku, l.quantity))
                .toList();
        return Optional.of(new OrderView(
                e.orderId, e.customerId, e.status, e.totalAmount, e.currency, lines, e.createdAt, e.updatedAt));
    }

    private List<OrderLineEntity> lines(UUID orderId) {
        return em.createQuery(
                        "select l from OrderLineEntity l where l.orderId = :id order by l.lineNo",
                        OrderLineEntity.class)
                .setParameter("id", orderId)
                .getResultList();
    }
}
