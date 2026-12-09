package com.electronics.backend.security;

import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.UserSessionRepository;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.InvalidBearerTokenException;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.time.LocalDateTime;
import java.util.Collection;

@Component
public class DatabaseJwtGrantedAuthoritiesConverter
        implements Converter<Jwt, Collection<GrantedAuthority>> {

    private final UserRepository userRepository;
    private final UserSessionRepository userSessionRepository;

    public DatabaseJwtGrantedAuthoritiesConverter(
            UserRepository userRepository,
            UserSessionRepository userSessionRepository
    ) {
        this.userRepository = userRepository;
        this.userSessionRepository = userSessionRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public Collection<GrantedAuthority> convert(Jwt jwt) {

        // 1. Validate subject.

        String email = jwt.getSubject();

        if (email == null || email.isBlank()) {
            throw invalidToken();
        }

        // 2. Validate required claims.

        Long sessionId = extractPositiveLong(
                jwt.getClaim("sid")
        );

        Integer tokenVersion = extractNonNegativeInteger(
                jwt.getClaim("ver")
        );

        // 3. Load user and current database roles.

        User user = userRepository.findByEmailWithRoles(email)
                .orElseThrow(this::invalidToken);

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw invalidToken();
        }

        // 4. Validate token version.

        if (user.getTokenVersion() == null
                || !user.getTokenVersion().equals(tokenVersion)) {

            throw invalidToken();
        }

        // 5. Verify session ownership.

        UserSession session = userSessionRepository
                .findByIdAndUserId(sessionId, user.getId())
                .orElseThrow(this::invalidToken);

        // 6. Validate session state and expiration.

        LocalDateTime now = LocalDateTime.now();

        if (session.getRevokedAt() != null
                || session.getExpiresAt() == null
                || session.getAbsoluteExpiresAt() == null
                || !session.getExpiresAt().isAfter(now)
                || !session.getAbsoluteExpiresAt().isAfter(now)) {

            throw invalidToken();
        }

        // 7. Return current database roles.

        return user.getRoles()
                .stream()
                .map(role -> {

                    String roleName = role.getName();

                    if (roleName == null || roleName.isBlank()) {
                        throw invalidToken();
                    }

                    return (GrantedAuthority) new SimpleGrantedAuthority(
                            "ROLE_" + roleName
                    );
                })
                .toList();
    }

    private Long extractPositiveLong(Object claim) {

        if (!(claim instanceof Number number)) {
            throw invalidToken();
        }

        try {
            long value = toBigInteger(number).longValueExact();

            if (value <= 0) {
                throw invalidToken();
            }

            return value;

        } catch (ArithmeticException | NumberFormatException exception) {
            throw invalidToken();
        }
    }

    private Integer extractNonNegativeInteger(Object claim) {

        if (!(claim instanceof Number number)) {
            throw invalidToken();
        }

        try {
            int value = toBigInteger(number).intValueExact();

            if (value < 0) {
                throw invalidToken();
            }

            return value;

        } catch (ArithmeticException | NumberFormatException exception) {
            throw invalidToken();
        }
    }

    private BigInteger toBigInteger(Number number) {

        if (number instanceof BigInteger bigInteger) {
            return bigInteger;
        }

        if (number instanceof BigDecimal bigDecimal) {
            return bigDecimal.toBigIntegerExact();
        }

        if (number instanceof Byte
                || number instanceof Short
                || number instanceof Integer
                || number instanceof Long) {

            return BigInteger.valueOf(number.longValue());
        }

        return new BigDecimal(number.toString()).toBigIntegerExact();
    }

    private InvalidBearerTokenException invalidToken() {

        return new InvalidBearerTokenException(
                "Invalid bearer token"
        );
    }
}