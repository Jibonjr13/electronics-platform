package com.electronics.backend.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtValidators;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;

@Configuration
@EnableConfigurationProperties(GoogleAuthProperties.class)
public class GoogleAuthConfig {

    private static final String GOOGLE_ISSUER =
            "https://accounts.google.com";

    private static final String GOOGLE_ISSUER_LEGACY =
            "accounts.google.com";

    private static final String GOOGLE_JWK_SET_URI =
            "https://www.googleapis.com/oauth2/v3/certs";

    @Bean(name = "googleJwtDecoder")
    public JwtDecoder googleJwtDecoder(
            GoogleAuthProperties properties
    ) {
        String jwkSetUri = properties.getJwkSetUri();

        if (!GOOGLE_JWK_SET_URI.equals(jwkSetUri)) {
            throw new IllegalStateException(
                    "Google JWK Set URI must use the official Google endpoint."
            );
        }

        if (properties.isEnabled()
                && (properties.getClientId() == null
                || properties.getClientId().isBlank())) {
            throw new IllegalStateException(
                    "Google OAuth Client ID is required when Google authentication is enabled."
            );
        }

        NimbusJwtDecoder decoder = NimbusJwtDecoder
                .withJwkSetUri(GOOGLE_JWK_SET_URI)
                .build();

        OAuth2TokenValidator<Jwt> googleTokenValidator = jwt -> {

            String issuer = jwt.getClaimAsString("iss");

            if (!GOOGLE_ISSUER.equals(issuer)
                    && !GOOGLE_ISSUER_LEGACY.equals(issuer)) {
                return validationFailure(
                        "Invalid Google token issuer."
                );
            }

            String clientId = properties.getClientId();

            boolean validAudience =
                    clientId != null
                    && !clientId.isBlank()
                    && jwt.getAudience() != null
                    && jwt.getAudience().contains(clientId);

            if (!validAudience) {
                return validationFailure(
                        "Invalid Google token audience."
                );
            }

            return OAuth2TokenValidatorResult.success();
        };

        decoder.setJwtValidator(
                new DelegatingOAuth2TokenValidator<>(
                        JwtValidators.createDefault(),
                        googleTokenValidator
                )
        );

        return decoder;
    }

    private OAuth2TokenValidatorResult validationFailure(
            String description
    ) {
        return OAuth2TokenValidatorResult.failure(
                new OAuth2Error(
                        "invalid_token",
                        description,
                        null
                )
        );
    }
}