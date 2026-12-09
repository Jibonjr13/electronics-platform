package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderStatusHistory;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.PaymentTransaction;

import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentStatus;
import com.electronics.backend.enums.PaymentTransactionStatus;
import com.electronics.backend.enums.PaymentTransactionType;

import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.PaymentTransactionRepository;
import com.electronics.backend.repository.OrderStatusHistoryRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class PaymentVerificationTransactionServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private PaymentTransactionRepository transactionRepository;

    @Mock
    private OrderStatusHistoryRepository historyRepository;

    @Mock
    private OrderExpiryService orderExpiryService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private CouponRedemptionLifecycleService couponLifecycleService;

    @InjectMocks
    private PaymentVerificationTransactionService service;

    private Order order;
    private Payment payment;
    private PaymentTransaction transaction;

    private static final String TRAN_ID = "SSL-TEST-1001";
    private static final String VAL_ID = "VAL-TEST-1001";
    private static final String BANK_TRANSACTION_ID = "BANK-1001";

    private static final BigDecimal AMOUNT =
            new BigDecimal("50000.00");

    @BeforeEach
    void setUp() {

        order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PENDING);
        order.setCurrency("BDT");
        order.setTotalAmount(AMOUNT);
        order.setExpiresAt(LocalDateTime.now().plusMinutes(15));

        payment = new Payment();
        payment.setId(10L);
        payment.setOrder(order);
        payment.setGateway("SSLCOMMERZ");
        payment.setAmount(AMOUNT);
        payment.setAmountPaid(BigDecimal.ZERO);
        payment.setCurrency("BDT");
        payment.setStatus(PaymentStatus.UNPAID);
        payment.setRiskReviewRequired(false);

        transaction = new PaymentTransaction();
        transaction.setId(100L);
        transaction.setPayment(payment);
        transaction.setGateway("SSLCOMMERZ");
        transaction.setTranId(TRAN_ID);
        transaction.setTransactionType(PaymentTransactionType.PAYMENT);
        transaction.setAmount(AMOUNT);
        transaction.setCurrency("BDT");
        transaction.setStatus(PaymentTransactionStatus.PENDING);

        when(transactionRepository.findByTranId(TRAN_ID))
                .thenReturn(Optional.of(transaction));

        when(orderRepository.findByIdForUpdate(1L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(1L))
                .thenReturn(Optional.of(payment));

        when(transactionRepository.findByTranIdForUpdate(TRAN_ID))
                .thenReturn(Optional.of(transaction));
    }

    // =========================================
    // Helper
    // =========================================

    private void applyVerifiedPayment() {

        service.applyVerifiedPayment(
                TRAN_ID,
                VAL_ID,
                BANK_TRANSACTION_ID,
                AMOUNT,
                "BDT",
                0,
                null,
                null,
                null,
                null,
                null,
                null,
                true
        );
    }

    // =========================================
    // 1. Normal successful payment
    // =========================================

    @Test
    void shouldConfirmOrderForNormalSuccessfulPayment() {

        applyVerifiedPayment();

        assertEquals(
                OrderStatus.CONFIRMED,
                order.getStatus()
        );

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        assertEquals(VAL_ID, transaction.getValId());

        assertEquals(
                BANK_TRANSACTION_ID,
                transaction.getGatewayReference()
        );

        // Successful payment must be marked as PAID.
        assertEquals(
                PaymentStatus.PAID,
                payment.getStatus()
        );

        // Full payment amount must be recorded.
        assertEquals(
                0,
                payment.getAmountPaid().compareTo(AMOUNT)
        );

        // Payment timestamp must be recorded.
        assertNotNull(payment.getPaidAt());

        assertFalse(payment.isRiskReviewRequired());

        verify(historyRepository).save(any(OrderStatusHistory.class));

        verify(notificationService).paymentReceived(
                order,
                payment,
                false
        );

        verify(orderExpiryService, never()).expireOrder(any());
    }

    // =========================================
    // 2. Late payment after order expiration
    // =========================================

    @Test
    void shouldFlagLatePaymentForManualReview() {

        order.setExpiresAt(LocalDateTime.now().minusMinutes(5));

        doAnswer(invocation -> {

            order.setStatus(OrderStatus.CANCELLED);

            return null;

        }).when(orderExpiryService).expireOrder(1L);

        applyVerifiedPayment();

        assertEquals(
                OrderStatus.CANCELLED,
                order.getStatus()
        );

        assertEquals(
                PaymentStatus.PAID,
                payment.getStatus()
        );

        assertEquals(
                0,
                payment.getAmountPaid().compareTo(AMOUNT)
        );

        assertTrue(payment.isRiskReviewRequired());

        assertEquals(1, payment.getRiskLevel());

        assertTrue(
                payment.getRiskTitle().startsWith(
                        "Successful payment"
                )
        );

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        verify(orderExpiryService).expireOrder(1L);

        verify(notificationService).paymentReceived(
                order,
                payment,
                true
        );

        verify(historyRepository, never()).save(any());
    }

    // =========================================
    // 3. Expired order could not be safely expired
    // =========================================

    @Test
    void shouldFlagExpiredOrderWhenExpiryServiceCannotCancelIt() {

        order.setExpiresAt(LocalDateTime.now().minusMinutes(5));

        doNothing().when(orderExpiryService).expireOrder(1L);

        applyVerifiedPayment();

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus()
        );

        assertEquals(
                PaymentStatus.PAID,
                payment.getStatus()
        );

        assertTrue(payment.isRiskReviewRequired());

        assertEquals(1, payment.getRiskLevel());

        assertTrue(
                payment.getRiskTitle().startsWith(
                        "Expired order"
                )
        );

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        verify(orderExpiryService).expireOrder(1L);

        verify(notificationService).paymentReceived(
                order,
                payment,
                true
        );

        verify(historyRepository, never()).save(any());
    }

    // =========================================
    // 4. Existing risk review must not be cleared
    // =========================================

    @Test
    void shouldPreserveExistingRiskReview() {

        payment.setRiskReviewRequired(true);
        payment.setRiskLevel(1);
        payment.setRiskTitle("Previous suspicious payment");

        applyVerifiedPayment();

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus()
        );

        assertEquals(
                PaymentStatus.PAID,
                payment.getStatus()
        );

        assertTrue(payment.isRiskReviewRequired());

        assertEquals(1, payment.getRiskLevel());

        assertTrue(
                payment.getRiskTitle().contains(
                        "Previous suspicious payment"
                )
        );

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        verify(notificationService).paymentReceived(
                order,
                payment,
                true
        );

        verify(historyRepository, never()).save(any());
    }

    // =========================================
    // 5. Idempotent callback
    // =========================================

    @Test
    void shouldIgnoreRepeatedSuccessfulCallbackWithSameValId() {

        transaction.setStatus(PaymentTransactionStatus.SUCCESS);
        transaction.setValId(VAL_ID);

        applyVerifiedPayment();

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus()
        );

        assertEquals(
                PaymentStatus.UNPAID,
                payment.getStatus()
        );

        verify(orderExpiryService, never()).expireOrder(any());

        verify(historyRepository, never()).save(any());

        verify(notificationService, never())
                .paymentReceived(any(), any(), anyBoolean());
    }

    // =========================================
    // 6. Multiple successful payment attempts
    // =========================================

    @Test
    void shouldFlagMultipleSuccessfulPaymentAttempts() {

        payment.setAmountPaid(new BigDecimal("50000.00"));
        payment.setStatus(PaymentStatus.PAID);

        applyVerifiedPayment();

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        assertTrue(payment.isRiskReviewRequired());

        assertEquals(1, payment.getRiskLevel());

        assertTrue(
                payment.getRiskTitle().startsWith(
                        "Multiple successful payment"
                )
        );

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus()
        );

        verify(orderExpiryService, never()).expireOrder(any());

        verify(historyRepository, never()).save(any());

        verify(notificationService, never())
                .paymentReceived(any(), any(), anyBoolean());
    }

    // =========================================
    // 7. EMI installment mismatch
    // =========================================

    @Test
    void shouldFlagEmiInstallmentMismatchForManualReview() {

        transaction.setEmiEnabled(true);
        transaction.setEmiSelectedInstallment(6);
        transaction.setEmiMaxInstOption(6);

        service.applyVerifiedPayment(
                TRAN_ID,
                VAL_ID,
                BANK_TRANSACTION_ID,
                AMOUNT,
                "BDT",
                0,
                null,
                3,
                new BigDecimal("5000.00"),
                "3 months EMI",
                "Test Bank",
                "Test Bank",
                true
        );

        assertEquals(
                PaymentTransactionStatus.SUCCESS,
                transaction.getStatus()
        );

        assertEquals(
                Integer.valueOf(3),
                transaction.getEmiInstalment()
        );

        assertEquals(
                Integer.valueOf(6),
                transaction.getEmiSelectedInstallment()
        );

        assertEquals(
                OrderStatus.PENDING,
                order.getStatus()
        );

        assertEquals(
                PaymentStatus.PAID,
                payment.getStatus()
        );

        assertTrue(payment.isRiskReviewRequired());

        assertEquals(1, payment.getRiskLevel());

        assertTrue(
                payment.getRiskTitle().contains(
                        "EMI installment mismatch"
                )
        );

        verify(notificationService).paymentReceived(
                order,
                payment,
                true
        );

        verify(historyRepository, never()).save(any());
    }
}