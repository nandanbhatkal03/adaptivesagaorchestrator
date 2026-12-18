package com.example.adaptivesaga.inventory.persistence;

import com.example.adaptivesaga.contracts.dto.OrderLine;
import com.example.adaptivesaga.inventory.application.InventoryRepository;
import com.example.adaptivesaga.inventory.domain.Reservation;
import com.example.adaptivesaga.inventory.domain.ReservationStatus;
import com.example.adaptivesaga.inventory.domain.StockLevel;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import java.time.Clock;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.stereotype.Repository;

/** JPA adapter; entities never leave this package. */
@Repository
class JpaInventoryRepository implements InventoryRepository {

    @PersistenceContext
    private EntityManager em;

    private final Clock clock;

    JpaInventoryRepository(Clock clock) {
        this.clock = clock;
    }

    @Override
    public Map<String, StockLevel> lockStock(Collection<String> skus) {
        List<ProductStockEntity> rows = em.createQuery(
                        "select s from ProductStockEntity s where s.sku in :skus order by s.sku",
                        ProductStockEntity.class)
                .setParameter("skus", skus)
                .setLockMode(LockModeType.PESSIMISTIC_WRITE)
                .getResultList();
        Map<String, StockLevel> levels = new LinkedHashMap<>();
        rows.forEach(r -> levels.put(r.sku, new StockLevel(r.sku, r.available, r.reserved)));
        return levels;
    }

    @Override
    public void saveStock(Collection<StockLevel> levels) {
        for (StockLevel level : levels) {
            ProductStockEntity e = em.find(ProductStockEntity.class, level.sku());
            e.available = level.available();
            e.reserved = level.reserved();
        }
    }

    @Override
    public Optional<Reservation> findReservation(UUID orderId) {
        return em.createQuery(
                        "select r from StockReservationEntity r where r.orderId = :id", StockReservationEntity.class)
                .setParameter("id", orderId)
                .getResultStream()
                .findFirst()
                .map(r -> Reservation.rehydrate(
                        r.reservationId,
                        r.orderId,
                        em
                                .createQuery(
                                        "select l from ReservationLineEntity l where l.reservationId = :id order by l.sku",
                                        ReservationLineEntity.class)
                                .setParameter("id", r.reservationId)
                                .getResultList()
                                .stream()
                                .map(l -> new OrderLine(l.sku, l.quantity))
                                .toList(),
                        ReservationStatus.valueOf(r.status)));
    }

    @Override
    public void insertReservation(Reservation reservation) {
        StockReservationEntity e = new StockReservationEntity();
        e.reservationId = reservation.reservationId();
        e.orderId = reservation.orderId();
        e.status = reservation.status().name();
        e.createdAt = clock.instant();
        em.persist(e);
        for (OrderLine line : reservation.lines()) {
            ReservationLineEntity l = new ReservationLineEntity();
            l.reservationId = reservation.reservationId();
            l.sku = line.sku();
            l.quantity = line.quantity();
            em.persist(l);
        }
    }

    @Override
    public void markReleased(Reservation reservation) {
        StockReservationEntity e = em.find(StockReservationEntity.class, reservation.reservationId());
        if (!ReservationStatus.RELEASED.name().equals(e.status)) {
            e.status = ReservationStatus.RELEASED.name();
            e.releasedAt = clock.instant();
        }
    }
}
