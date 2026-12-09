package com.electronics.backend.security;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Cipher;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;

import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Arrays;
import java.util.Base64;

@Service
public class EmailPayloadEncryptionService {

    private static final String ALGORITHM = "AES/GCM/NoPadding";

    private static final int KEY_LENGTH_BYTES = 32;

    private static final int NONCE_LENGTH_BYTES = 12;

    private static final int TAG_LENGTH_BITS = 128;

    private final SecretKey secretKey;

    private final SecureRandom secureRandom = new SecureRandom();

    public EmailPayloadEncryptionService(
            @Value("${app.security.email-encryption-key}")
            String base64Key
    ) {

        byte[] keyBytes;

        try {
            keyBytes = Base64.getDecoder().decode(base64Key);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Email encryption key must be valid Base64",
                    exception
            );
        }

        if (keyBytes.length != KEY_LENGTH_BYTES) {
            throw new IllegalStateException(
                    "AES-256 requires exactly 32 bytes of key"
            );
        }

        this.secretKey = new SecretKeySpec(keyBytes, "AES");

        Arrays.fill(keyBytes, (byte) 0);
    }

    public String encrypt(String plainText) {

        if (plainText == null) {
            throw new IllegalArgumentException(
                    "Plain text cannot be null"
            );
        }

        try {

            byte[] nonce = new byte[NONCE_LENGTH_BYTES];

            secureRandom.nextBytes(nonce);

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            GCMParameterSpec parameterSpec =
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce);

            cipher.init(Cipher.ENCRYPT_MODE, secretKey, parameterSpec);

            byte[] encryptedBytes = cipher.doFinal(
                    plainText.getBytes(java.nio.charset.StandardCharsets.UTF_8)
            );

            byte[] combined = new byte[nonce.length + encryptedBytes.length];

            System.arraycopy(
                    nonce, 0,
                    combined, 0,
                    nonce.length
            );

            System.arraycopy(
                    encryptedBytes, 0,
                    combined, nonce.length,
                    encryptedBytes.length
            );

            return Base64.getEncoder().encodeToString(combined);

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Failed to encrypt email content",
                    exception
            );
        }
    }

    public String decrypt(String encryptedText) {

        if (encryptedText == null) {
            throw new IllegalArgumentException(
                    "Encrypted text cannot be null"
            );
        }

        byte[] combined;

        try {
            combined = Base64.getDecoder().decode(encryptedText);
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException(
                    "Invalid encrypted email content",
                    exception
            );
        }

        if (combined.length <= NONCE_LENGTH_BYTES) {
            throw new IllegalStateException(
                    "Encrypted email content is invalid"
            );
        }

        try {

            byte[] nonce = Arrays.copyOfRange(
                    combined,
                    0,
                    NONCE_LENGTH_BYTES
            );

            byte[] encryptedBytes = Arrays.copyOfRange(
                    combined,
                    NONCE_LENGTH_BYTES,
                    combined.length
            );

            Cipher cipher = Cipher.getInstance(ALGORITHM);

            GCMParameterSpec parameterSpec =
                    new GCMParameterSpec(TAG_LENGTH_BITS, nonce);

            cipher.init(Cipher.DECRYPT_MODE, secretKey, parameterSpec);

            byte[] decryptedBytes = cipher.doFinal(encryptedBytes);

            return new String(
                    decryptedBytes,
                    java.nio.charset.StandardCharsets.UTF_8
            );

        } catch (GeneralSecurityException exception) {

            throw new IllegalStateException(
                    "Failed to decrypt email content",
                    exception
            );
        }
    }
}
