
package com.electronics.backend.controller;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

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
import org.springframework.transaction.annotation.Transactional;
import org.springframework.security.crypto.password.PasswordEncoder;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class UserControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;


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
        user.setPasswordHash(
                passwordEncoder.encode("TestPassword123!")
        );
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


    @Test
    void shouldAllowCustomerToViewOwnProfile() throws Exception {

        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/users/{id}", customer.getId())
                        .with(authenticateAs(
                                customer.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email")
                .value(customer.getEmail()));
    }


    @Test
    void shouldDenyCustomerAccessToAnotherUsersProfile()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/users/{id}", customerB.getId())
                        .with(authenticateAs(
                                customerA.getEmail(),
                                "CUSTOMER"
                        ))
        )
        .andExpect(status().isForbidden());
    }


    @Test
    void shouldAllowCustomerToUpdateOwnProfile() throws Exception {

        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                put("/api/users/{id}", customer.getId())
                        .with(authenticateAs(
                                customer.getEmail(),
                                "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Updated Customer",
                                    "phone": "01712345678"
                                }
                                """)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name")
                .value("Updated Customer"))
        .andExpect(jsonPath("$.phone")
                .value("01712345678"));
    }


    @Test
    void shouldDenyCustomerFromUpdatingAnotherUsersProfile()
            throws Exception {

        User customerA = createUser("CUSTOMER");
        User customerB = createUser("CUSTOMER");

        mockMvc.perform(
                put("/api/users/{id}", customerB.getId())
                        .with(authenticateAs(
                                customerA.getEmail(),
                                "CUSTOMER"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Hacked User",
                                    "phone": "01999999999"
                                }
                                """)
        )
        .andExpect(status().isForbidden());
    }


    @Test
    void shouldAllowAdminToViewAnotherUsersProfile()
            throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/users/{id}", customer.getId())
                        .with(authenticateAs(
                                admin.getEmail(),
                                "ADMIN"
                        ))
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.email")
                .value(customer.getEmail()));
    }


    @Test
    void shouldAllowAdminToUpdateAnotherUsersProfile()
            throws Exception {

        User admin = createUser("ADMIN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                put("/api/users/{id}", customer.getId())
                        .with(authenticateAs(
                                admin.getEmail(),
                                "ADMIN"
                        ))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                    "name": "Admin Updated Name",
                                    "phone": "01812345678"
                                }
                                """)
        )
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.name")
                .value("Admin Updated Name"));
    }


    @Test
    void shouldDenyTechnicianFromViewingUserProfile()
            throws Exception {

        User technician = createUser("TECHNICIAN");
        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/users/{id}", customer.getId())
                        .with(authenticateAs(
                                technician.getEmail(),
                                "TECHNICIAN"
                        ))
        )
        .andExpect(status().isForbidden());
    }


    @Test
    void shouldRejectUnauthenticatedProfileAccess()
            throws Exception {

        User customer = createUser("CUSTOMER");

        mockMvc.perform(
                get("/api/users/{id}", customer.getId())
        )
        .andExpect(status().isUnauthorized());
    }
}
