package com.electronics.backend.security;

import com.electronics.backend.config.JwtProperties;

import java.time.Instant;
import java.util.Collection;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.stereotype.Service;

@Service
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final JwtProperties jwtProperties;

    public JwtService(
            JwtEncoder jwtEncoder,
            JwtProperties jwtProperties
    ) {
        this.jwtEncoder = jwtEncoder;
        this.jwtProperties = jwtProperties;
    }

    public String generateAccessToken(
            String email,
            Collection<String> roles,
            Long sessionId,
            Integer tokenVersion
    ) {

        // 1. Validate input.

        if (email == null || email.isBlank()
                || roles == null
                || roles.isEmpty()
                || sessionId == null
                || sessionId <= 0
                || tokenVersion == null
                || tokenVersion < 0) {

            throw new IllegalArgumentException(
                    "Invalid access token claims"
            );
        }

        if (roles.stream().anyMatch(
                role -> role == null || role.isBlank()
        )) {
            throw new IllegalArgumentException(
                    "Invalid access token roles"
            );
        }

        // 2. Validate JWT configuration.

        String issuer = jwtProperties.getIssuer();

        long expiration = jwtProperties.getAccessTokenExpiration();

        if (issuer == null
                || issuer.isBlank()
                || expiration <= 0) {

            throw new IllegalStateException(
                    "Invalid JWT configuration"
            );
        }

        // 3. Create token timestamps.

        Instant now = Instant.now();

        Instant expiresAt = now.plusSeconds(expiration);

        // 4. Build JWT claims.

        JwtClaimsSet claims = JwtClaimsSet.builder()
                .issuer(issuer)
                .subject(email)
                .issuedAt(now)
                .expiresAt(expiresAt)
                .claim("roles", roles)
                .claim("sid", sessionId)
                .claim("ver", tokenVersion)
                .build();

        // 5. Sign using HS256.

        JwsHeader header = JwsHeader
                .with(MacAlgorithm.HS256)
                .build();

        // 6. Encode and return JWT.

        return jwtEncoder.encode(
                JwtEncoderParameters.from(header, claims)
        ).getTokenValue();
    }
}