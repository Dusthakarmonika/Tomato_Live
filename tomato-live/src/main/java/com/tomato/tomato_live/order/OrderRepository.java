package com.tomato.tomato_live.order;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;
import com.tomato.tomato_live.order.OrderStatus;

import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Optional<Order> findByIdempotencyKey(String idempotencyKey);
    long countByRiderIdAndStatusIn(Long riderId,List<OrderStatus> statuses);
    List<Order> findByRiderIdAndStatusIn(Long riderId, List<OrderStatus> statuses);
    @Lock(LockModeType.PESSIMISTIC_WRITE)
@Query("SELECT o FROM Order o WHERE o.id = :id")
Optional<Order> findByIdForUpdate(@Param("id") Long id);

List<Order> findByStatusAndRiderIdIsNull(OrderStatus status);
}
