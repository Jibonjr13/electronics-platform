
package com.electronics.backend.repository;

import com.electronics.backend.entity.Payment;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;

import java.util.Optional;

public interface PaymentRepository extends JpaRepository<Payment, Long> {

    Optional<Payment> findByOrderId(Long orderId);

    boolean existsByOrderId(Long orderId);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.id = :paymentId")
    Optional<Payment> findByIdForUpdate(
        @Param("paymentId") Long paymentId
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM Payment p WHERE p.order.id = :orderId")
    Optional<Payment> findByOrderIdForUpdate(
        @Param("orderId") Long orderId
    );



    @Query("""
            SELECT COALESCE(SUM(p.amountPaid - p.amountRefunded), 0)
            FROM Payment p
            WHERE p.currency = 'BDT'
            AND p.amountPaid > 0
            """)
    BigDecimal getNetPaymentsReceived();
}
