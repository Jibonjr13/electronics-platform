package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;


import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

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
class AddressIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;



    // Create a test user with the specified role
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


    // Create JWT authentication for a specific role
    private org.springframework.test.web.servlet.request.RequestPostProcessor
            authenticateAs(String email, String role) {

        return jwt()
                .jwt(token -> token
                        .subject(email)
                        .claim("roles", List.of(role))
                )
                .authorities(
                        new SimpleGrantedAuthority("ROLE_" + role)
                );
    }


    // Valid address JSON for API requests
    private String validAddressJson(String fullName) {

        return """
                {
                    "fullName": "%s",
                    "phone": "01712345678",
                    "addressLine": "House 12, Road 5",
                    "area": "Dhanmondi",
                    "city": "Dhaka",
                    "district": "Dhaka",
                    "division": "Dhaka",
                    "postalCode": "1205",
                    "country": "Bangladesh",
                    "isDefault": false
                }
                """.formatted(fullName);
    }


    // Create an address through the real API and return its ID
    private Long createAddress(String email, String fullName)
            throws Exception {

        MvcResult result = mockMvc.perform(
                post("/api/addresses")
                        .with(authenticateAs(email, "CUSTOMER"))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson(fullName))
        )
        .andExpect(status().isCreated())
        .andReturn();

        String response = result.getResponse().getContentAsString();

        String id = response.replaceAll(
                "(?s).*\"id\"\\s*:\\s*(\\d+).*",
                "$1"
        );

        return Long.parseLong(id);
    }


    @Test
    void shouldCreateFirstAddressAsDefaultAndSecondAsNonDefault()
            throws Exception {

        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                post("/api/addresses")
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson("First Address"))
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.fullName").value("First Address"))
        .andExpect(jsonPath("$.isDefault").value(true));

        mockMvc.perform(
                post("/api/addresses")
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson("Second Address"))
        )
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.fullName").value("Second Address"))
        .andExpect(jsonPath("$.isDefault").value(false));
    }


    @Test
    void shouldAllowCustomerToViewOnlyOwnAddresses()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        createAddress(customerA.getEmail(), "Customer A Address");
        createAddress(customerB.getEmail(), "Customer B Address");

        mockMvc.perform(
                get("/api/addresses")
                        .with(authenticateAs(
                                customerA.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].fullName")
                .value("Customer A Address"));
    }


    @Test
    void shouldAllowCustomerToSetAnotherOwnAddressAsDefault()
            throws Exception {

        User customer = createUser("CUSTOMER");

        createAddress(customer.getEmail(), "First Address");

        Long secondAddressId = createAddress(
                customer.getEmail(), "Second Address"
        );

        mockMvc.perform(
                patch("/api/addresses/{id}/default", secondAddressId)
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.isDefault").value(true));

        mockMvc.perform(
                get("/api/addresses")
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$[0].fullName")
                .value("Second Address"))
        .andExpect(jsonPath("$[0].isDefault").value(true))
        .andExpect(jsonPath("$[1].isDefault").value(false));
    }


    @Test
    void shouldPatchOnlyProvidedAddressFields()
            throws Exception {

        User customer = createUser("CUSTOMER");

        Long addressId = createAddress(
                customer.getEmail(), "Original Name"
        );

        mockMvc.perform(
                patch("/api/addresses/{id}", addressId)
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "city": "Chattogram"
                                }
                                """)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.fullName")
                .value("Original Name"))
        .andExpect(jsonPath("$.city")
                .value("Chattogram"))
        .andExpect(jsonPath("$.district")
                .value("Dhaka"));
    }


    @Test
    void shouldNotAllowCustomerToUpdateAnotherCustomersAddress()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        Long addressId = createAddress(
                customerB.getEmail(), "Customer B Address"
        );

        mockMvc.perform(
                org.springframework.test.web.servlet.request.MockMvcRequestBuilders
                        .put("/api/addresses/{id}", addressId)
                        .with(authenticateAs(
                                customerA.getEmail(), "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(validAddressJson("Modified Address"))
        )
        .andExpect(status().isNotFound());
    }


    @Test
    void shouldNotAllowCustomerToDeleteAnotherCustomersAddress()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        Long addressId = createAddress(
                customerB.getEmail(), "Customer B Address"
        );

        mockMvc.perform(
                delete("/api/addresses/{id}", addressId)
                        .with(authenticateAs(
                                customerA.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isNotFound());
    }


    @Test
    void shouldPromoteAnotherAddressWhenDefaultAddressIsDeleted()
            throws Exception {

        User customer = createUser("CUSTOMER");

        Long firstAddressId = createAddress(
                customer.getEmail(), "First Address"
        );

        createAddress(customer.getEmail(), "Second Address");

        mockMvc.perform(
                delete("/api/addresses/{id}", firstAddressId)
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isNoContent());

        mockMvc.perform(
                get("/api/addresses")
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.length()").value(1))
        .andExpect(jsonPath("$[0].fullName")
                .value("Second Address"))
        .andExpect(jsonPath("$[0].isDefault").value(true));
    }


    @Test
    void shouldRejectInvalidAddressRequest()
            throws Exception {

        User customer = createUser("CUSTOMER");

        String invalidJson = """
                {
                    "fullName": "Invalid Address",
                    "phone": "ABC123",
                    "addressLine": "House 12",
                    "area": "Dhanmondi",
                    "city": "Dhaka",
                    "district": "Dhaka",
                    "division": "Dhaka",
                    "postalCode": "1205",
                    "country": "Bangladesh",
                    "isDefault": false
                }
                """;

        mockMvc.perform(
                post("/api/addresses")
                        .with(authenticateAs(
                                customer.getEmail(), "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(invalidJson)
        )
        .andExpect(status().isBadRequest());
    }


    @Test
    void shouldRejectUnauthenticatedAddressAccess()
            throws Exception {

        mockMvc.perform(
                get("/api/addresses")
        )
        .andExpect(status().isUnauthorized());
    }


    @Test
    void shouldDenyAdminAccessToCustomerAddressApi()
            throws Exception {

        User admin = createUser("ADMIN");

        mockMvc.perform(
                get("/api/addresses")
                        .with(authenticateAs(
                                admin.getEmail(), "ADMIN"
                        ))
        )
        .andExpect(status().isForbidden());
    }
}
