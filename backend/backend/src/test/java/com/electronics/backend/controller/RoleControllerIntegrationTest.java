package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class RoleControllerIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JwtEncoder jwtEncoder;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    private User createUser(String roleName) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();

        user.setName("Role Test User");
        user.setEmail(
                "role-test-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setTokenVersion(0);
        user.setRoles(new HashSet<>(Set.of(role)));

        return userRepository.saveAndFlush(user);
    }

    private UserSession createSession(User user) {

        LocalDateTime now = LocalDateTime.now();

        UserSession session = new UserSession();

        session.setUser(user);
        session.setRefreshTokenHash(
                UUID.randomUUID().toString()
        );
        session.setFamilyId(UUID.randomUUID().toString());
        session.setExpiresAt(now.plusDays(30));
        session.setAbsoluteExpiresAt(now.plusDays(90));
        session.setLastUsedAt(now);

        return userSessionRepository.saveAndFlush(session);
    }

    private String generateAccessToken(
            User user,
            String role
    ) {

        UserSession session = createSession(user);

        Instant now = Instant.now();

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer("electronics-platform")
                .subject(user.getEmail())
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300))
                .claim("roles", List.of(role))
                .claim("sid", session.getId())
                .claim("ver", user.getTokenVersion())
                .build();

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }

    @Test
    void shouldAllowAdminToAccessAllRoles() throws Exception {

        User admin = createUser("ADMIN");

        String token = generateAccessToken(
                admin,
                "ADMIN"
        );

        mockMvc.perform(
                get("/api/roles")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void shouldDenyCustomerAccessToAllRoles() throws Exception {

        User customer = createUser("CUSTOMER");

        String token = generateAccessToken(
                customer,
                "CUSTOMER"
        );

        mockMvc.perform(
                get("/api/roles")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldDenyTechnicianAccessToAllRoles() throws Exception {

        User technician = createUser("TECHNICIAN");

        String token = generateAccessToken(
                technician,
                "TECHNICIAN"
        );

        mockMvc.perform(
                get("/api/roles")
                        .header(
                                HttpHeaders.AUTHORIZATION,
                                "Bearer " + token
                        )
        )
                .andExpect(status().isForbidden());
    }

    @Test
    void shouldRejectUnauthenticatedAccessToAllRoles()
            throws Exception {

        mockMvc.perform(
                get("/api/roles")
        )
                .andExpect(status().isUnauthorized());
    }
}