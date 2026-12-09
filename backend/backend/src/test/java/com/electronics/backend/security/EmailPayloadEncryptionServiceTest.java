
package com.electronics.backend.security;

import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.*;

class EmailPayloadEncryptionServiceTest {

    private EmailPayloadEncryptionService createService() {

        // Test-only key. Never use this key in production.
        byte[] testKey = new byte[32];

        String base64Key = Base64.getEncoder()
                .encodeToString(testKey);

        return new EmailPayloadEncryptionService(base64Key);
    }

    @Test
    void shouldEncryptAndDecryptSuccessfully() {

        EmailPayloadEncryptionService service = createService();

        String originalText =
                "Hello Customer, please verify your email.";

        String encryptedText = service.encrypt(originalText);

        String decryptedText = service.decrypt(encryptedText);

        assertNotEquals(originalText, encryptedText);

        assertEquals(originalText, decryptedText);
    }

    @Test
    void shouldGenerateDifferentCiphertextForSameText() {

        EmailPayloadEncryptionService service = createService();

        String originalText = "Hello Customer";

        String encrypted1 = service.encrypt(originalText);
        String encrypted2 = service.encrypt(originalText);

        assertNotEquals(encrypted1, encrypted2);

        assertEquals(originalText, service.decrypt(encrypted1));
        assertEquals(originalText, service.decrypt(encrypted2));
    }

    @Test
    void shouldRejectTamperedCiphertext() {

        EmailPayloadEncryptionService service = createService();

        String encryptedText = service.encrypt("Secret Email");

        byte[] encryptedBytes =
                Base64.getDecoder().decode(encryptedText);

        encryptedBytes[encryptedBytes.length - 1] ^= 1;

        String tamperedText =
                Base64.getEncoder().encodeToString(encryptedBytes);

        assertThrows(
                IllegalStateException.class,
                () -> service.decrypt(tamperedText)
        );
    }
}
