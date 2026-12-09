package com.electronics.backend.service;

import com.electronics.backend.dto.CartItemRequest;
import com.electronics.backend.dto.CartQuantityUpdateRequest;
import com.electronics.backend.dto.CartResponse;

import com.electronics.backend.entity.Cart;
import com.electronics.backend.entity.CartItem;
import com.electronics.backend.entity.Product;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.ProductPriceStatus;

import com.electronics.backend.repository.CartItemRepository;
import com.electronics.backend.repository.CartRepository;
import com.electronics.backend.repository.ProductRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CartServiceTbaTest {

    @Mock
    private CartRepository cartRepository;

    @Mock
    private CartItemRepository cartItemRepository;

    @Mock
    private ProductRepository productRepository;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private CartService cartService;

    private User customer;
    private Cart cart;
    private Product product;

    private static final String CUSTOMER_EMAIL =
            "customer@example.com";

    @BeforeEach
    void setUp() {

        customer = mock(User.class);
        when(customer.getId()).thenReturn(10L);

        cart = mock(Cart.class);
        when(cart.getId()).thenReturn(100L);

        product = mock(Product.class);

        when(product.getPriceStatus())
                .thenReturn(ProductPriceStatus.TBA);
    }

    @Test
    void shouldRejectAddingTbaProductToCart() {

        when(product.isActive()).thenReturn(true);

        when(userRepository.findByEmailForUpdate(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(cartRepository.findByUserIdForUpdate(10L))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findAllByCartIdForUpdate(100L))
                .thenReturn(List.of());

        when(productRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.addToCart(
                        CUSTOMER_EMAIL,
                        new CartItemRequest(50L, 1)
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(cartItemRepository, never())
                .save(any(CartItem.class));
    }

    @Test
    void shouldReturnExistingTbaCartItemWithoutPriceOrLineTotal() {

        CartItem cartItem = mock(CartItem.class);

        when(userRepository.findByEmail(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(cartRepository.findByUser_Id(10L))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findAllByCart_Id(100L))
                .thenReturn(List.of(cartItem));

        when(cartItem.getProduct()).thenReturn(product);
        when(cartItem.getQuantity()).thenReturn(2);

        when(product.getId()).thenReturn(50L);
        when(product.getName()).thenReturn("TBA Laptop");
        when(product.getSku()).thenReturn("TBA-LAPTOP-001");
        when(product.getPrice()).thenReturn(null);
        when(product.getStockQuantity()).thenReturn(10);
        when(product.getImageUrl()).thenReturn(null);

        CartResponse response =
                cartService.getCart(CUSTOMER_EMAIL);

        assertEquals(1, response.items().size());
        assertEquals(2, response.totalQuantity());

        assertTrue(response.containsTbaItems());
        assertNull(response.subtotal());

        assertEquals(
                ProductPriceStatus.TBA,
                response.items().get(0).priceStatus()
        );

        assertNull(response.items().get(0).price());
        assertNull(response.items().get(0).lineTotal());
    }

    @Test
    void shouldRejectUpdatingQuantityOfExistingTbaProduct() {

        CartItem cartItem = mock(CartItem.class);

        when(product.isActive()).thenReturn(true);
        when(product.getId()).thenReturn(50L);

        when(userRepository.findByEmailForUpdate(CUSTOMER_EMAIL))
                .thenReturn(Optional.of(customer));

        when(cartRepository.findByUserIdForUpdate(10L))
                .thenReturn(Optional.of(cart));

        when(cartItemRepository.findAllByCartIdForUpdate(100L))
                .thenReturn(List.of(cartItem));

        when(cartItem.getProduct()).thenReturn(product);

        when(productRepository.findByIdForUpdate(50L))
                .thenReturn(Optional.of(product));

        ResponseStatusException exception = assertThrows(
                ResponseStatusException.class,
                () -> cartService.updateQuantity(
                        CUSTOMER_EMAIL,
                        50L,
                        new CartQuantityUpdateRequest(3)
                )
        );

        assertEquals(
                HttpStatus.CONFLICT,
                exception.getStatusCode()
        );

        verify(cartItemRepository, never())
                .save(any(CartItem.class));
    }
}