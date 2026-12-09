package com.electronics.backend.security;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class JwtAuthenticationConverterTest {

    @Autowired
    private JwtAuthenticationConverter converter;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    private User createUser(
            String roleName,
            AccountStatus status
    ) {

        Role role = roleRepository.findByName(roleName)
                .orElseThrow();

        User user = new User();

        user.setName("JWT Test User");
        user.setEmail(
                "jwt-test-" + UUID.randomUUID() + "@example.com"
        );
        user.setPasswordHash("test-password-hash");
        user.setAccountStatus(status);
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

    private Jwt createJwt(
            String email,
            List<String> claimedRoles,
            Long sessionId,
            Integer tokenVersion
    ) {

        return Jwt.withTokenValue("sample-token")
                .header("alg", "HS256")
                .subject(email)
                .claim("roles", claimedRoles)
                .claim("sid", sessionId)
                .claim("ver", tokenVersion)
                .build();
    }

    private Jwt createJwtForUser(
            User user,
            List<String> claimedRoles
    ) {

        UserSession session = createSession(user);

        return createJwt(
                user.getEmail(),
                claimedRoles,
                session.getId(),
                user.getTokenVersion()
        );
    }

    private Set<String> getRoleAuthorities(Jwt jwt) {

        return converter.convert(jwt)
                .getAuthorities()
                .stream()
                .map(GrantedAuthority::getAuthority)
                .filter(authority -> authority.startsWith("ROLE_"))
                .collect(Collectors.toSet());
    }

    @Test
    void shouldUseDatabaseRolesInsteadOfJwtRolesClaim() {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        Jwt jwt = createJwtForUser(
                user,
                List.of("ADMIN")
        );

        Set<String> authorities = getRoleAuthorities(jwt);

        assertThat(authorities)
                .containsExactly("ROLE_CUSTOMER")
                .doesNotContain("ROLE_ADMIN");
    }

    @Test
    void shouldRejectJwtForBlockedAccount() {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.BLOCKED
        );

        Jwt jwt = createJwt(
                user.getEmail(),
                List.of("CUSTOMER"),
                1L,
                user.getTokenVersion()
        );

        assertThatThrownBy(() -> converter.convert(jwt))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void shouldRejectJwtForDisabledAccount() {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.DISABLED
        );

        Jwt jwt = createJwt(
                user.getEmail(),
                List.of("CUSTOMER"),
                1L,
                user.getTokenVersion()
        );

        assertThatThrownBy(() -> converter.convert(jwt))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void shouldRejectJwtForNonexistentUser() {

        Jwt jwt = createJwt(
                "missing-user@example.com",
                List.of("ADMIN"),
                1L,
                0
        );

        assertThatThrownBy(() -> converter.convert(jwt))
                .isInstanceOf(InvalidBearerTokenException.class);
    }

    @Test
    void shouldUseUpdatedDatabaseRolesForExistingJwt() {

        User user = createUser(
                "CUSTOMER",
                AccountStatus.ACTIVE
        );

        Jwt jwt = createJwtForUser(
                user,
                List.of("ADMIN")
        );

        assertThat(getRoleAuthorities(jwt))
                .containsExactly("ROLE_CUSTOMER");

        Role adminRole = roleRepository.findByName("ADMIN")
                .orElseThrow();

        user.setRoles(new HashSet<>(Set.of(adminRole)));

        userRepository.saveAndFlush(user);

        assertThat(getRoleAuthorities(jwt))
                .containsExactly("ROLE_ADMIN");
    }
}