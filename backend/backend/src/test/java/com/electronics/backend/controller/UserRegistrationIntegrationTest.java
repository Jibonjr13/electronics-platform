package com.electronics.backend.controller;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.UUID;

import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserRegistrationIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Test
    void shouldRegisterNewUserWithCustomerRoleOnly() throws Exception {

        String email = "registration-" + UUID.randomUUID()
                + "@example.com";

        String requestBody = """
                {
                    "name": "Registration Test User",
                    "email": "%s",
                    "password": "StrongPassword123!",
                    "phone": "01712345678"
                }
                """.formatted(email);

        // Send public registration request
        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))

                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value(email))
                .andExpect(jsonPath("$.name")
                        .value("Registration Test User"));

        // Find the newly registered user
        User savedUser = userRepository.findByEmail(email)
                .orElseThrow();

        // Verify account status
        assertEquals(
                AccountStatus.PENDING_VERIFICATION,
                savedUser.getAccountStatus()
        );

        // Verify role assignment
        assertEquals(1, savedUser.getRoles().size());

        assertTrue(
                savedUser.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("CUSTOMER"))
        );

        assertFalse(
                savedUser.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("ADMIN"))
        );

        assertFalse(
                savedUser.getRoles().stream()
                        .anyMatch(role -> role.getName().equals("TECHNICIAN"))
        );
    }


    @Test
    void shouldRejectRegistrationWithBlankName() throws Exception {

        String email = "blank-name-" + UUID.randomUUID()
                + "@example.com";

        String requestBody = """
                {
                    "name": "",
                    "email": "%s",
                    "password": "StrongPassword123!",
                    "phone": "01712345678"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());

        assertFalse(userRepository.existsByEmail(email));
    }

    @Test
    void shouldRejectRegistrationWithInvalidEmail() throws Exception {

        String requestBody = """
                {
                    "name": "Test User",
                    "email": "invalid-email",
                    "password": "StrongPassword123!",
                    "phone": "01712345678"
                }
                """;

        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectRegistrationWithShortPassword() throws Exception {

        String email = "short-password-" + UUID.randomUUID()
                + "@example.com";

        String requestBody = """
                {
                    "name": "Test User",
                    "email": "%s",
                    "password": "Short123!",
                    "phone": "01712345678"
                }
                """.formatted(email);

        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isBadRequest());

        assertFalse(userRepository.existsByEmail(email));
    }


    @Test
    void shouldRejectRegistrationWithDuplicateEmail() throws Exception {

        String email = "duplicate-" + UUID.randomUUID()
                + "@example.com";

        String requestBody = """
                {
                    "name": "Duplicate Test User",
                    "email": "%s",
                    "password": "StrongPassword123!",
                    "phone": "01712345678"
                }
                """.formatted(email);

        // First registration: should succeed
        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isCreated());

        // Second registration with the same email: should fail
        mockMvc.perform(post("/api/users/register")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message")
                        .value("Email already registered"));

        // Verify that only one user exists with this email
        assertTrue(userRepository.existsByEmail(email));
    }
}