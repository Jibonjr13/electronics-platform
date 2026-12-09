
package com.electronics.backend.controller;

import com.electronics.backend.entity.Order;
import com.electronics.backend.entity.Payment;
import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;

import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.enums.OrderStatus;
import com.electronics.backend.enums.PaymentMethod;
import com.electronics.backend.enums.PaymentStatus;

import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;

import jakarta.persistence.EntityManager;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CustomerOrderControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private EntityManager entityManager;


    private User createUser(String roleName) {

        String email = roleName.toLowerCase()
                + "-" + UUID.randomUUID()
                + "@example.com";

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();

        user.setName("Test " + roleName);
        user.setEmail(email);
        user.setPasswordHash("TestPassword123!");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(role)));

        return userRepository.saveAndFlush(user);
    }


    private RequestPostProcessor authenticateAs(
            String email,
            String role
    ) {

        return jwt()
                .jwt(token -> token
                        .subject(email)
                        .claim("roles", List.of(role))
                )
                .authorities(
                        new SimpleGrantedAuthority("ROLE_" + role)
                );
    }


    private Order createOrder(User customer) {

        Order order = new Order();

        order.setOrderNumber(
                "ORD-" + UUID.randomUUID()
        );

        order.setUser(customer);

        order.setSubtotal(new BigDecimal("70000.00"));
        order.setShippingCost(new BigDecimal("100.00"));
        order.setDiscountAmount(BigDecimal.ZERO);
        order.setTotalAmount(new BigDecimal("70100.00"));

        order.setCurrency("BDT");
        order.setStatus(OrderStatus.PENDING);
        order.setStockDeducted(false);

        order.setShippingMethodName("Standard Delivery");

        order.setShippingFullName("Test Customer");
        order.setShippingPhone("01712345678");
        order.setShippingAddressLine("House 12, Road 5");
        order.setShippingArea("Dhanmondi");
        order.setShippingCity("Dhaka");
        order.setShippingDistrict("Dhaka");
        order.setShippingDivision("Dhaka");
        order.setShippingPostalCode("1205");
        order.setShippingCountry("Bangladesh");

        entityManager.persist(order);
        entityManager.flush();

        Payment payment = new Payment();

        payment.setOrder(order);
        payment.setPaymentMethod(PaymentMethod.COD);
        payment.setAmount(new BigDecimal("70100.00"));
        payment.setAmountPaid(BigDecimal.ZERO);
        payment.setAmountRefunded(BigDecimal.ZERO);
        payment.setCurrency("BDT");
        payment.setStatus(PaymentStatus.UNPAID);

        entityManager.persist(payment);
        entityManager.flush();

        return order;
    }


    @Test
    void shouldAllowCustomerToViewOwnOrders()
            throws Exception {

        User customer = createUser("CUSTOMER");

        Order order = createOrder(customer);

        mockMvc.perform(
                get("/api/orders")
                        .with(authenticateAs(
                                customer.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].id")
                .value(order.getId()))
        .andExpect(jsonPath("$[0].orderNumber")
                .value(order.getOrderNumber()))
        .andExpect(jsonPath("$[0].status")
                .value("PENDING"))
        .andExpect(jsonPath("$[0].paymentMethod")
                .value("COD"))
        .andExpect(jsonPath("$[0].paymentStatus")
                .value("UNPAID"))
        .andExpect(jsonPath("$[0].canCancel")
                .value(true));
    }


    @Test
    void shouldAllowCustomerToViewOwnOrderDetails()
            throws Exception {

        User customer = createUser("CUSTOMER");

        Order order = createOrder(customer);

        mockMvc.perform(
                get("/api/orders/{orderId}", order.getId())
                        .with(authenticateAs(
                                customer.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id")
                .value(order.getId()))
        .andExpect(jsonPath("$.orderNumber")
                .value(order.getOrderNumber()))
        .andExpect(jsonPath("$.status")
                .value("PENDING"))
        .andExpect(jsonPath("$.shippingAddress.fullName")
                .value("Test Customer"))
        .andExpect(jsonPath("$.shippingAddress.city")
                .value("Dhaka"))
        .andExpect(jsonPath("$.payment.method")
                .value("COD"))
        .andExpect(jsonPath("$.payment.status")
                .value("UNPAID"))
        .andExpect(jsonPath("$.items.length()")
                .value(0))
        .andExpect(jsonPath("$.canCancel")
                .value(true));
    }


    @Test
    void shouldNotAllowCustomerToViewAnotherCustomersOrder()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        Order order = createOrder(customerB);

        mockMvc.perform(
                get("/api/orders/{orderId}", order.getId())
                        .with(authenticateAs(
                                customerA.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isNotFound());
    }


    @Test
    void shouldNotAllowCustomerToCancelAnotherCustomersOrder()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        Order order = createOrder(customerB);

        mockMvc.perform(
                post("/api/orders/{orderId}/cancel", order.getId())
                        .with(authenticateAs(
                                customerA.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isNotFound());
    }


    @Test
    void shouldDenyAdminAccessToCustomerOrderApi()
            throws Exception {

        User admin = createUser("ADMIN");

        mockMvc.perform(
                get("/api/orders")
                        .with(authenticateAs(
                                admin.getEmail(),
                                "ADMIN"
                        ))
        )
        .andExpect(status().isForbidden());
    }


    @Test
    void shouldDenyTechnicianAccessToCustomerOrderApi()
            throws Exception {

        User technician = createUser("TECHNICIAN");

        mockMvc.perform(
                get("/api/orders")
                        .with(authenticateAs(
                                technician.getEmail(),
                                "TECHNICIAN"
                        ))
        )
        .andExpect(status().isForbidden());
    }


    @Test
    void shouldRejectUnauthenticatedOrderAccess()
            throws Exception {

        mockMvc.perform(
                get("/api/orders")
                        .accept(MediaType.APPLICATION_JSON)
        )
        .andExpect(status().isUnauthorized());
    }
}
