package com.electronics.backend.service;

import com.electronics.backend.dto.CheckoutRequest;

import com.electronics.backend.entity.Address;
import com.electronics.backend.entity.Cart;
import com.electronics.backend.entity.CartItem;
import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.ShippingMethod;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.ProductPriceStatus;

import com.electronics.backend.repository.AddressRepository;
import com.electronics.backend.repository.CartItemRepository;
import com.electronics.backend.repository.CartRepository;
import com.electronics.backend.repository.OrderRepository;
import com.electronics.backend.repository.PaymentRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.ShippingMethodRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CheckoutServiceTbaTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private AddressRepository addressRepository;

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private OrderRepository orderRepository;

    @Mock
    private PaymentRepository paymentRepository;

    @Mock
    private ShippingMethodRepository shippingMethodRepository;

    @Mock
    private NotificationService notificationService;

    @InjectMocks
    private CheckoutService checkoutService;

    private User customer;
    private Address address;
    private Cart cart;
    private CartItem cartItem;
    private Product product;
    private ShippingMethod shippingMethod;

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    private static final String IDEMPOTENCY_KEY =
            "tba-checkout-test-001";

    @BeforeEach
    void setUp() {

        customer = mock(User.class);
        when(customer.getId()).thenReturn(10L);

        address = mock(Address.class);

        cart = mock(Cart.class);
        when(cart.getId()).thenReturn(30L);

        cartItem = mock(CartItem.class);
        when(cartItem.getQuantity()).thenReturn(2);

        product = mock(Product.class);
        when(product.getId()).thenReturn(50L);
        when(product.getName()).thenReturn("TBA Laptop");
        when(product.isActive()).thenReturn(true);
        when(product.getPriceStatus())
                .thenReturn(ProductPriceStatus.TBA);

        when(cartItem.getProduct()).thenReturn(product);

        shippingMethod = mock(ShippingMethod.class);
        when(shippingMethod.getDeliveryCharge())
                .thenReturn(new BigDecimal("100.00"));
    }

    @Test
    void shouldRejectCheckoutWhenCartContainsTbaProduct() {

        when(userRepository.findByEmailForUpdate(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(orderRepository.findByCheckoutIdempotencyKey(
                IDEMPOTENCY_KEY
        )).thenReturn(Optional.empty());

        when(shippingMethodRepository
                .findByDefaultMethodTrueAndActiveTrue())
                .thenReturn(Optional.of(shippingMethod));

        when(addressRepository.findByIdAndUserId(20L, 10L))
                .thenReturn(Optional.of(address));

        when(cartRepository.findByUserIdForUpdate(10L))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findAllByCartIdForUpdate(30L))
                .thenReturn(List.of(cartItem));

        when(productRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> checkoutService.createCheckout(
                        CUSTOMER_EMAIL,
                        IDEMPOTENCY_KEY,
                        new CheckoutRequest(
                                20L,
                                PaymentMethod.COD
                        )
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        // No order may be created.
        verify(orderRepository, never())
                .saveAndFlush(any(Order.class));

        // No payment may be created.
        verify(paymentRepository, never())
                .saveAndFlush(any(Payment.class));

        // No order notification may be sent.
        verify(notificationService, never())
                .orderPlaced(any(), any());

        // Cart items must not be deleted.
        verify(cartItemRepository, never())
                .deleteAll(anyList());

        verify(cartItemRepository, never())
                .deleteAllByCart_Id(anyLong());

        // Product stock must not be deducted.
        verify(product, never())
                .setStockQuantity(anyInt());


    }
}
