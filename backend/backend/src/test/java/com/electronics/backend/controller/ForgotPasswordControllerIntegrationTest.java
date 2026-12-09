
package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc(addFilters = false)
@ActiveProfiles("test")
@Transactional
class ForgotPasswordControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    private static final String MESSAGE =
            "If an account exists for this email, password reset instructions will be sent.";

    @Test
    void shouldReturnSuccessForExistingActiveUser() throws Exception {

        // 1. Find CUSTOMER role
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow();

        // 2. Create active user
        String email = "controller-" + UUID.randomUUID() + "@example.com";

        User user = new User();

        user.setName("Controller Test User");
        user.setEmail(email);
        user.setPasswordHash(
                passwordEncoder.encode("OldPassword123!")
        );
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(customerRole)));

        userRepository.save(user);

        // 3. Send HTTP request
        mockMvc.perform(
                post("/api/users/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s"
                                }
                                """.formatted(email))
        )
        // 4. Verify HTTP response
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value(MESSAGE));
    }

    @Test
    void shouldReturnSameResponseForUnknownEmail() throws Exception {

        String email = "unknown-" + UUID.randomUUID() + "@example.com";

        mockMvc.perform(
                post("/api/users/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "%s"
                                }
                                """.formatted(email))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value(MESSAGE));
    }

    @Test
    void shouldRejectInvalidEmailFormat() throws Exception {

        mockMvc.perform(
                post("/api/users/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": "invalid-email"
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }

    @Test
    void shouldRejectBlankEmail() throws Exception {

        mockMvc.perform(
                post("/api/users/forgot-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "email": ""
                                }
                                """)
        )
        .andExpect(status().isBadRequest());
    }
}
