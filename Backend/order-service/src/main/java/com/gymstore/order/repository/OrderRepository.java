package com.gymstore.order.repository;

import java.time.LocalDateTime;
import java.util.List;

import com.gymstore.order.entity.Order;
import com.gymstore.order.enums.OrderStatus;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

import org.springframework.data.jpa.repository.Lock;

import jakarta.persistence.LockModeType;

public interface OrderRepository extends JpaRepository<Order, Long> {

    Page<Order> findByUserId(String userId, Pageable pageable);

    Page<Order> findByStatus(OrderStatus status, Pageable pageable);

    @Query("""
            select o from Order o
            left join fetch o.items
            where o.id = :id
            """)
    Optional<Order> findDetailById(@Param("id") Long id);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select o from Order o where o.id = :id")
    Optional<Order> findLockedById(@Param("id") Long id);

    Optional<Order> findByOrderNumber(String orderNumber);

    Optional<Order> findByProcessInstanceId(String processInstanceId);

    @Query("""
            select o from Order o
            where o.paymentMethod = 'VNPAY'
            and o.status in (com.gymstore.order.enums.OrderStatus.PENDING, com.gymstore.order.enums.OrderStatus.PAYMENT_FAILED)
            and o.createdAt <= :threshold
            """)
    List<Order> findExpiredUnpaidOrders(@Param("threshold") LocalDateTime threshold);
}
