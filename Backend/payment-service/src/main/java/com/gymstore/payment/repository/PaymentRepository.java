package com.gymstore.payment.repository;

import com.gymstore.payment.entity.Payment;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.List;
import com.gymstore.payment.enums.PaymentStatus;

import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(String orderId);

    List<Payment> findByPaymentMethodAndStatusOrderByCreatedAtAsc(String paymentMethod, PaymentStatus status);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.orderId = :orderId")
    Optional<Payment> findLockedByOrderId(@Param("orderId") String orderId);

    @Lock(jakarta.persistence.LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Payment p where p.gatewayReference = :reference")
    Optional<Payment> findLockedByGatewayReference(@Param("reference") String reference);

    Optional<Payment> findByGatewayReference(String reference);
}
