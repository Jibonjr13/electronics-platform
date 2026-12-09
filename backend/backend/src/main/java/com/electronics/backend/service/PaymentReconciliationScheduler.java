
package com.electronics.backend.service;

import com.electronics.backend.entity.PaymentTransaction;
import com.electronics.backend.enums.PaymentTransactionStatus;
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
public class PaymentReconciliationScheduler {

    private final PaymentTransactionRepository transactionRepository;
    private final PaymentCallbackReconciliationService reconciliationService;

    private static final int STALE_AFTER_MINUTES = 2;

    @Scheduled(fixedDelayString =
            "${payment.reconciliation.fixed-delay-ms:60000}")
    public void reconcileStaleTransactions() {

        LocalDateTime cutoff = LocalDateTime.now()
                .minusMinutes(STALE_AFTER_MINUTES);

        List<PaymentTransaction> transactions =
                transactionRepository
                        .findTop100ByStatusInAndUpdatedAtBeforeOrderByUpdatedAtAsc(
                                List.of(
                                        PaymentTransactionStatus.INITIATED,
                                        PaymentTransactionStatus.PENDING
                                ),
                                cutoff
                        );

        for (PaymentTransaction transaction : transactions) {

            try {
                reconciliationService.reconcile(
                        transaction.getTranId()
                );

            } catch (Exception exception) {

                // Continue with other transactions.
                // Never log gateway credentials or full responses.
                log.warn(
                        "Payment reconciliation could not complete"
                );
            }
        }
    }
}
