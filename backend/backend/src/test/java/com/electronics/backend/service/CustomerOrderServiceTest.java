package com.electronics.backend.service;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.OrderItem;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.OrderActorType;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import com.electronics.backend.repository.OrderItemRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.OrderStatusHistoryRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CustomerOrderServiceTest {

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private OrderItemRepository orderItemRepository;

    @Mock
    private OrderStatusHistoryRepository historyRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private CouponRedemptionLifecycleService couponLifecycleService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private FlashSaleReservationService flashSaleReservationService;

    private CustomerOrderService customerOrderService;

    private User customer;
    private User anotherCustomer;
    private Order order;
    private Payment payment;

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    @BeforeEach
    void setUp() {

        customerOrderService = new CustomerOrderService(
                orderRepository,
                orderItemRepository,
                historyRepository,
                paymentRepository,
                productRepository,
                userRepository,
                couponLifecycleService,
                notificationService,
                flashSaleReservationService
        );

        customer = new User();
        customer.setId(10L);
        customer.setEmail(CUSTOMER_EMAIL);

        anotherCustomer = new User();
        anotherCustomer.setId(20L);
        anotherCustomer.setEmail("another@example.com");

        order = new Order();
        order.setId(100L);
        order.setUser(customer);
        order.setOrderNumber("ORD-TEST-100");
        order.setStatus(OrderStatus.PENDING);
        order.setStockDeducted(true);
        order.setCurrency("BDT");

        payment = new Payment();
        payment.setId(200L);
        payment.setOrder(order);
        payment.setPaymentMethod(PaymentMethod.COD);
        payment.setStatus(PaymentStatus.UNPAID);
        payment.setAmount(new BigDecimal("1000.00"));
        payment.setAmountPaid(BigDecimal.ZERO);
        payment.setAmountRefunded(BigDecimal.ZERO);
        payment.setCurrency("BDT");
    }

    @Test
    void shouldRejectAccessToAnotherCustomersOrder() {

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        order.setUser(anotherCustomer);

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.NOT_FOUND,
                exception.getStatusCode()
        );

        verify(paymentRepository, never())
                .findByOrderIdForUpdate(any());

        verify(orderItemRepository, never())
                .findAllByOrderId(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldRejectCancellationWhenOnlinePaymentIsPending() {

        payment.setPaymentMethod(PaymentMethod.ONLINE);
        payment.setStatus(PaymentStatus.PENDING);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertTrue(order.isStockDeducted());

        verify(orderItemRepository, never())
                .findAllByOrderId(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldRejectCancellationWhenPaymentRequiresRiskReview() {

        payment.setRiskReviewRequired(true);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertTrue(order.isStockDeducted());

        verify(orderItemRepository, never())
                .findAllByOrderId(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldRestoreStockAndCancelCodOrder() {

        Product product = new Product();
        product.setId(50L);
        product.setStockQuantity(8);

        OrderItem item = new OrderItem();
        item.setOrder(order);
        item.setProduct(product);
        item.setProductName("Test Laptop");
        item.setSku("TEST-LAPTOP");
        item.setUnitPrice(new BigDecimal("1000.00"));
        item.setQuantity(2);
        item.setLineTotal(new BigDecimal("2000.00"));
        item.setProductDiscountAmount(BigDecimal.ZERO);
        item.setCouponDiscountAmount(BigDecimal.ZERO);
        item.setNetLineTotal(new BigDecimal("2000.00"));

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        when(orderItemRepository.findAllByOrderId(100L))
                .thenReturn(List.of(item));

        when(productRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(product));

        customerOrderService.cancelOrder(
                100L,
                CUSTOMER_EMAIL
        );

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertFalse(order.isStockDeducted());

        // Original stock 8 + cancelled order quantity 2.
        assertEquals(10, product.getStockQuantity());

        verify(historyRepository).save(
                argThat(history ->
                        history.getPreviousStatus() == OrderStatus.PENDING
                        && history.getNewStatus() == OrderStatus.CANCELLED
                        && history.getActorType() == OrderActorType.CUSTOMER
                        && history.getChangedBy().getId().equals(10L)
                        && "Order cancelled by customer".equals(
                                history.getReason()
                        )
                )
        );

        verify(flashSaleReservationService, times(1))
                .release(order);

        verify(couponLifecycleService, times(1))
                .release(order, "Customer cancelled order");

        verify(notificationService).orderStatusChanged(
                order,
                OrderStatus.PENDING,
                OrderStatus.CANCELLED,
                "Order cancelled by customer"
        );
    }

    @Test
    void shouldNotRestoreStockTwiceWhenStockWasAlreadyRestored() {

        order.setStockDeducted(false);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        customerOrderService.cancelOrder(
                100L,
                CUSTOMER_EMAIL
        );

        assertEquals(OrderStatus.CANCELLED, order.getStatus());
        assertFalse(order.isStockDeducted());

        verify(orderItemRepository, never())
                .findAllByOrderId(any());

        verify(productRepository, never())
                .findByIdForUpdate(any());

        // Reservation releases still happen even if stock was
        // already restored.
        verify(flashSaleReservationService, times(1))
                .release(order);

        verify(couponLifecycleService, times(1))
                .release(order, "Customer cancelled order");

        verify(notificationService).orderStatusChanged(
                order,
                OrderStatus.PENDING,
                OrderStatus.CANCELLED,
                "Order cancelled by customer"
        );
    }

    @Test
    void shouldRejectCancellationOfShippedOrder() {

        order.setStatus(OrderStatus.SHIPPED);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(paymentRepository, never())
                .findByOrderIdForUpdate(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldRejectCancellationOfDeliveredOrder() {

        order.setStatus(OrderStatus.DELIVERED);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(paymentRepository, never())
                .findByOrderIdForUpdate(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldRejectCancellationWhenPaymentRecordDoesNotExist() {

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.empty());

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> customerOrderService.cancelOrder(
                        100L,
                        CUSTOMER_EMAIL
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertTrue(order.isStockDeducted());

        verify(orderItemRepository, never())
                .findAllByOrderId(any());

        verify(couponLifecycleService, never())
                .release(any(), any());

        verify(flashSaleReservationService, never())
                .release(any());

        verify(notificationService, never())
                .orderStatusChanged(any(), any(), any(), any());
    }

    @Test
    void shouldAllowCancellationWhenOnlinePaymentFailed() {

        payment.setPaymentMethod(PaymentMethod.ONLINE);
        payment.setStatus(PaymentStatus.FAILED);

        order.setStockDeducted(false);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByIdForUpdate(100L))
                .thenReturn(Optional.of(order));

        when(paymentRepository.findByOrderIdForUpdate(100L))
                .thenReturn(Optional.of(payment));

        customerOrderService.cancelOrder(
                100L,
                CUSTOMER_EMAIL
        );

        assertEquals(OrderStatus.CANCELLED, order.getStatus());

        verify(flashSaleReservationService)
                .release(order);

        verify(couponLifecycleService)
                .release(order, "Customer cancelled order");

        verify(notificationService).orderStatusChanged(
                order,
                OrderStatus.PENDING,
                OrderStatus.CANCELLED,
                "Order cancelled by customer"
        );
    }
}