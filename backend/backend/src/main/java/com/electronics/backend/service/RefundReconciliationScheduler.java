
package com.electronics.backend.service;

import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;
import com.electronics.backend.repository.PaymentTransactionRepository;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class RefundReconciliationScheduler {

    private final PaymentTransactionRepository transactionRepository;
    private final RefundReconciliationService reconciliationService;

    @Scheduled(
        fixedDelayString =
            "${payment.refund-reconciliation.fixed-delay-ms:60000}"
    )
    public void reconcilePendingRefunds() {

        LocalDateTime cutoff = LocalDateTime.now().minusMinutes(2);

        List<PaymentTransaction> pendingRefunds =
            transactionRepository
                .findTop100ByTransactionTypeAndStatusAndRefundRefIdIsNotNullAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                    PaymentTransactionType.REFUND,
                    PaymentTransactionStatus.PENDING,
                    cutoff
                );

        for (PaymentTransaction transaction : pendingRefunds) {

            try {
                reconciliationService.reconcile(
                    transaction.getTranId()
                );

            } catch (Exception ex) {

                log.error(
                    "Refund reconciliation failed for transaction ID: {}. Error type: {}",
                    transaction.getId(),
                    ex.getClass().getSimpleName()
                );
            }
        }
    }
}
