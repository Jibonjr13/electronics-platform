package com.electronics.backend.security;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TokenGeneratorTest {

    @Test
    void shouldGenerateSecureTokenAndHash() {

        TokenGenerator generator = new TokenGenerator();

        String token1 = generator.generateToken();
        String token2 = generator.generateToken();

        String hash = generator.hashToken(token1);

        assertNotNull(token1);
        assertNotEquals(token1, token2);

        assertEquals(64, hash.length());

        assertEquals(
                generator.hashToken(token1),
                hash
        );

        assertNotEquals(
                generator.hashToken(token1),
                generator.hashToken(token2)
        );
    }
}