
package com.electronics.backend.repository;

import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;

import jakarta.persistence.LockModeType;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Collection;

public interface PaymentTransactionRepository
        extends JpaRepository<PaymentTransaction, Long> {

    Optional<PaymentTransaction> findByTranId(String tranId);

    Optional<PaymentTransaction> findByIdempotencyKey(
        String idempotencyKey
    );

    List<PaymentTransaction> findAllByPaymentIdOrderByCreatedAtDesc(
        Long paymentId
    );

    boolean existsByTranId(String tranId);

    boolean existsByIdempotencyKey(String idempotencyKey);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
        SELECT pt FROM PaymentTransaction pt
        WHERE pt.tranId = :tranId
    """)
    Optional<PaymentTransaction> findByTranIdForUpdate(
        @Param("tranId") String tranId
    );


    List<PaymentTransaction> findTop100ByStatusInAndUpdatedAtBeforeOrderByUpdatedAtAsc(
            Collection<PaymentTransactionStatus> statuses,
            LocalDateTime cutoff
    );

    List<PaymentTransaction> findAllByPaymentIdAndTransactionTypeOrderByCreatedAtDesc(
        Long paymentId,
        PaymentTransactionType transactionType
    );


    @Query("""
        SELECT pt
        FROM PaymentTransaction pt
        JOIN FETCH pt.payment p
        JOIN FETCH p.order o
        WHERE pt.tranId = :tranId
    """)
    Optional<PaymentTransaction> findByTranIdWithPaymentAndOrder(
        @Param("tranId") String tranId
    );

    List<PaymentTransaction>
    findTop100ByTransactionTypeAndStatusAndRefundRefIdIsNotNullAndUpdatedAtBeforeOrderByUpdatedAtAsc(
        PaymentTransactionType transactionType,
        PaymentTransactionStatus status,
        LocalDateTime cutoff
    );

    boolean existsByPayment_IdAndTransactionTypeAndStatusAndRefundRefIdIsNull(
        Long paymentId,
        PaymentTransactionType transactionType,
        PaymentTransactionStatus status
    );




}
