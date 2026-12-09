
package com.electronics.backend.controller;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class AccountManagementControllerIntegrationTest {

    @Autowired
    MockMvc mockMvc;

    @Autowired
    UserRepository users;

    @Autowired
    RoleRepository roles;

    @Autowired
    UserSessionRepository sessions;

    @Autowired
    EntityManager entityManager;

    private User createCustomer() {
        Role role = roles.findByName("CUSTOMER").orElseThrow();

        User user = new User();
        user.setName("Account Controller Test");
        user.setEmail("account-controller-" + UUID.randomUUID() + "@example.com");
        user.setPasswordHash("not-used-in-this-test");
        user.setUsername("acct_" + UUID.randomUUID()
                .toString().replace("-", "").substring(0, 12));
        user.setAccountStatus(AccountStatus.ACTIVE);
        user.setEmailVerifiedAt(LocalDateTime.now());
        user.setFailedLoginAttempts(0);
        user.setRoles(new HashSet<>(List.of(role)));

        return users.saveAndFlush(user);
    }

    private UserSession createSession(User user) {
        LocalDateTime now = LocalDateTime.now();

        UserSession session = new UserSession();
        session.setUser(user);
        session.setRefreshTokenHash(
                UUID.randomUUID().toString().replace("-", "").repeat(2));
        session.setFamilyId(UUID.randomUUID().toString());
        session.setExpiresAt(now.plusDays(7));
        session.setAbsoluteExpiresAt(now.plusDays(30));
        session.setLastUsedAt(now);
        session.setDeviceLabel("Integration test browser");

        return sessions.saveAndFlush(session);
    }

    @Test
    void profileEndpointUpdatesUserAndReturnsNoContent() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/account/profile")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Updated Account Name",
                        "phone": "+8801712345678",
                        "username": "updated_account",
                        "avatarUrl": "https://example.com/avatar.png"
                    }
                    """))
            .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        User updated = users.findById(user.getId()).orElseThrow();

        assertEquals("Updated Account Name", updated.getName());
        assertEquals("+8801712345678", updated.getPhone());
        assertEquals("updated_account", updated.getUsername());
        assertEquals("https://example.com/avatar.png", updated.getAvatarUrl());
    }

    @Test
    void profileEndpointRejectsInvalidUsername() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/account/profile")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Updated Name",
                        "phone": "",
                        "username": "bad username",
                        "avatarUrl": null
                    }
                    """))
            .andExpect(status().isBadRequest());

        entityManager.clear();

        assertNotEquals(
                "bad username",
                users.findById(user.getId()).orElseThrow().getUsername()
        );
    }

    @Test
    void profileEndpointRejectsNonHttpsAvatarUrl() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/account/profile")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                        "name": "Updated Name",
                        "phone": "",
                        "username": "valid_account",
                        "avatarUrl": "http://example.com/a.png"
                    }
                    """))
            .andExpect(status().isBadRequest());
    }

    @Test
    void appearanceEndpointPersistsAllowedTheme() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/account/appearance")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"theme\":\"dark\"}"))
            .andExpect(status().isNoContent());

        entityManager.flush();
        entityManager.clear();

        assertEquals(
                "DARK",
                users.findById(user.getId()).orElseThrow().getThemePreference()
        );
    }

    @Test
    void appearanceEndpointRejectsUnsupportedTheme() throws Exception {
        User user = createCustomer();

        mockMvc.perform(put("/api/account/appearance")
                .with(jwt().jwt(token -> token.subject(user.getEmail())))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"theme\":\"neon\"}"))
            .andExpect(status().isBadRequest());
    }

    @Test
    void sessionsEndpointMarksCurrentSession() throws Exception {
        User user = createCustomer();
        UserSession current = createSession(user);

        mockMvc.perform(get("/api/account/sessions")
                .with(jwt().jwt(token ->
                        token.subject(user.getEmail())
                                .claim("sid", current.getId()))))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$[0].id").value(current.getId()))
            .andExpect(jsonPath("$[0].current").value(true));
    }

    @Test
    void endpointCannotRevokeCurrentSession() throws Exception {
        User user = createCustomer();
        UserSession current = createSession(user);

        mockMvc.perform(delete("/api/account/sessions/" + current.getId())
                .with(jwt().jwt(token ->
                        token.subject(user.getEmail())
                                .claim("sid", current.getId()))))
            .andExpect(status().isBadRequest());

        assertNull(
                sessions.findById(current.getId()).orElseThrow().getRevokedAt()
        );
    }

    @Test
    void endpointCannotRevokeAnotherUsersSession() throws Exception {
        User owner = createCustomer();
        User attacker = createCustomer();
        UserSession ownersSession = createSession(owner);

        mockMvc.perform(delete("/api/account/sessions/" + ownersSession.getId())
                .with(jwt().jwt(token ->
                        token.subject(attacker.getEmail())
                                .claim("sid", 99999L))))
            .andExpect(status().isNotFound());

        assertNull(
                sessions.findById(ownersSession.getId()).orElseThrow().getRevokedAt()
        );
    }
}
