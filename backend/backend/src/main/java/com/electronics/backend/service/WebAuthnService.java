
package com.electronics.backend.service;

import com.electronics.backend.entity.User;
import com.electronics.backend.entity.WebAuthnChallenge;
import com.electronics.backend.entity.WebAuthnCredential;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.repository.WebAuthnChallengeRepository;
import com.electronics.backend.repository.WebAuthnCredentialRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigInteger;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.security.AlgorithmParameters;
import java.security.KeyFactory;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.SecureRandom;
import java.security.Signature;
import java.security.spec.ECGenParameterSpec;
import java.security.spec.ECParameterSpec;
import java.security.spec.ECPublicKeySpec;
import java.security.spec.RSAPublicKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

@Service
public class WebAuthnService {

    private static final String REGISTRATION = "REGISTRATION";
    private static final String AUTHENTICATION = "AUTHENTICATION";

    private final UserRepository users;
    private final WebAuthnChallengeRepository challenges;
    private final WebAuthnCredentialRepository credentials;
    private final PasswordEncoder passwordEncoder;

    private final ObjectMapper json = new ObjectMapper();
    private final SecureRandom random = new SecureRandom();

    @Value("${app.frontend-url}")
    private String frontendUrl;

    @Value("${app.security.webauthn.rp-id:}")
    private String configuredRpId;

    @Value("${app.security.webauthn.rp-name:Electronics Platform}")
    private String rpName;

    public WebAuthnService(
            UserRepository users,
            WebAuthnChallengeRepository challenges,
            WebAuthnCredentialRepository credentials,
            PasswordEncoder passwordEncoder) {

        this.users = users;
        this.challenges = challenges;
        this.credentials = credentials;
        this.passwordEncoder = passwordEncoder;
    }

    // ---------------------------------------------------------
    // Registration options
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> registrationOptions(
            Long userId,
            String currentPassword) {

        User user = userForUpdate(userId);

        if (user.getPasswordHash() == null
                || !passwordEncoder.matches(
                        currentPassword,
                        user.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect");
        }

        String challenge = newChallenge(user, REGISTRATION);

        List<Map<String, Object>> exclude =
                credentials.findAllByUser_IdOrderByCreatedAtDesc(userId)
                        .stream()
                        .map(c -> Map.<String, Object>of(
                                "type", "public-key",
                                "id", c.getCredentialId()))
                        .toList();

        Map<String, Object> options = new LinkedHashMap<>();

        options.put("challenge", challenge);

        options.put(
                "rp",
                Map.of(
                        "name", rpName,
                        "id", rpId()));

        options.put(
                "user",
                Map.of(
                        "id", b64(Long.toString(userId)
                                .getBytes(StandardCharsets.UTF_8)),
                        "name", user.getEmail(),
                        "displayName",
                        user.getName() == null || user.getName().isBlank()
                                ? user.getEmail()
                                : user.getName()));

        options.put(
                "pubKeyCredParams",
                List.of(
                        Map.of(
                                "type", "public-key",
                                "alg", -7),
                        Map.of(
                                "type", "public-key",
                                "alg", -257)));

        options.put("timeout", 60000);
        options.put("attestation", "none");

        options.put(
                "authenticatorSelection",
                Map.of(
                        "residentKey", "preferred",
                        "userVerification", "required"));

        options.put("excludeCredentials", exclude);

        return options;
    }

    // ---------------------------------------------------------
    // Complete registration
    // ---------------------------------------------------------

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public void completeRegistration(
            Long userId,
            String credentialId,
            String clientData,
            String attestationObject,
            String label) {

        User user = userForUpdate(userId);

        JsonNode client = verifyClientData(
                clientData,
                REGISTRATION);

        consumeChallenge(
                user,
                REGISTRATION,
                client.path("challenge").asText());

        try {

            byte[] attestation = decode(attestationObject);

            CborReader attestationReader =
                    new CborReader(attestation);

            Object decodedAttestation = attestationReader.read();

            if (attestationReader.hasRemaining()
                    || !(decodedAttestation instanceof Map<?, ?>)) {
                invalid();
            }

            Map<?, ?> object = (Map<?, ?>) decodedAttestation;

            if (!"none".equals(object.get("fmt"))
                    || !(object.get("attStmt") instanceof Map<?, ?>)
                    || !(object.get("authData") instanceof byte[])) {
                invalid();
            }

            Map<?, ?> attestationStatement =
                    (Map<?, ?>) object.get("attStmt");

            if (!attestationStatement.isEmpty()) {
                invalid();
            }

            byte[] authData = (byte[]) object.get("authData");

            if (authData.length < 55
                    || !MessageDigest.isEqual(
                            Arrays.copyOfRange(authData, 0, 32),
                            sha256(rpId().getBytes(StandardCharsets.UTF_8)))) {
                invalid();
            }

            int flags = authData[32] & 0xff;

            if ((flags & 0x05) != 0x05
                    || (flags & 0x40) == 0) {
                invalid();
            }

            long signCount = Integer.toUnsignedLong(
                    ByteBuffer.wrap(authData, 33, 4)
                            .order(ByteOrder.BIG_ENDIAN)
                            .getInt());

            int credentialLength = Short.toUnsignedInt(
                    ByteBuffer.wrap(authData, 53, 2)
                            .order(ByteOrder.BIG_ENDIAN)
                            .getShort());

            if (credentialLength < 1
                    || credentialLength > 1024
                    || authData.length <= 55 + credentialLength) {
                invalid();
            }

            byte[] rawCredentialId = Arrays.copyOfRange(
                    authData,
                    55,
                    55 + credentialLength);

            String encodedCredentialId = b64(rawCredentialId);

            if (!MessageDigest.isEqual(
                    decode(credentialId),
                    rawCredentialId)) {
                invalid();
            }

            byte[] cose = Arrays.copyOfRange(
                    authData,
                    55 + credentialLength,
                    authData.length);

            CborReader coseReader = new CborReader(cose);
            Object decodedCose = coseReader.read();

            if (coseReader.hasRemaining()
                    || !(decodedCose instanceof Map<?, ?>)) {
                invalid();
            }

            Map<?, ?> coseKey = (Map<?, ?>) decodedCose;

            KeyMaterial material = publicKeyFromCose(coseKey);

            if (credentials.findByUser_IdAndCredentialId(
                    userId,
                    encodedCredentialId).isPresent()) {

                throw new ResponseStatusException(
                        HttpStatus.CONFLICT,
                        "This passkey is already registered");
            }

            WebAuthnCredential credential = new WebAuthnCredential();

            credential.setUser(user);
            credential.setCredentialId(encodedCredentialId);

            credential.setPublicKey(
                    Base64.getEncoder().encodeToString(
                            material.key().getEncoded()));

            credential.setAlgorithm(material.algorithm());
            credential.setSignCount(signCount);
            credential.setLabel(cleanLabel(label));

            credentials.save(credential);

        } catch (ResponseStatusException ex) {

            throw ex;

        } catch (Exception ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid passkey registration response");
        }
    }

    // ---------------------------------------------------------
    // Authentication options
    // ---------------------------------------------------------

    @Transactional
    public Map<String, Object> authenticationOptions(String email) {

        User user = users.findByEmail(
                        email == null
                                ? ""
                                : email.trim().toLowerCase(Locale.ROOT))
                .filter(u -> u.getAccountStatus()
                        == com.electronics.backend.enums.AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Passkey sign-in is unavailable"));

        List<WebAuthnCredential> available =
                credentials.findAllByUser_IdOrderByCreatedAtDesc(
                        user.getId());

        if (available.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Passkey sign-in is unavailable");
        }

        String challenge = newChallenge(user, AUTHENTICATION);

        Map<String, Object> options = new LinkedHashMap<>();

        options.put("challenge", challenge);
        options.put("rpId", rpId());
        options.put("timeout", 60000);
        options.put("userVerification", "required");

        options.put(
                "allowCredentials",
                available.stream()
                        .map(c -> Map.<String, Object>of(
                                "type", "public-key",
                                "id", c.getCredentialId()))
                        .toList());

        return options;
    }

    // ---------------------------------------------------------
    // Verify authentication
    // ---------------------------------------------------------

    @Transactional(noRollbackFor = ResponseStatusException.class)
    public User verifyAuthentication(
            String email,
            String credentialId,
            String clientData,
            String authenticatorData,
            String signature) {

        User user = users.findByEmailForUpdate(
                        email == null
                                ? ""
                                : email.trim().toLowerCase(Locale.ROOT))
                .filter(u -> u.getAccountStatus()
                        == com.electronics.backend.enums.AccountStatus.ACTIVE)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED,
                        "Passkey sign-in failed"));

        JsonNode client = verifyClientData(
                clientData,
                AUTHENTICATION);

        consumeChallenge(
                user,
                AUTHENTICATION,
                client.path("challenge").asText());

        WebAuthnCredential credential =
                credentials.findByUser_IdAndCredentialId(
                                user.getId(),
                                credentialId)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.UNAUTHORIZED,
                                "Passkey sign-in failed"));

        byte[] authData = decode(authenticatorData);

        if (authData.length < 37
                || !MessageDigest.isEqual(
                        Arrays.copyOfRange(authData, 0, 32),
                        sha256(rpId().getBytes(StandardCharsets.UTF_8)))
                || (authData[32] & 0x05) != 0x05) {

            invalid();
        }

        long count = Integer.toUnsignedLong(
                ByteBuffer.wrap(authData, 33, 4)
                        .order(ByteOrder.BIG_ENDIAN)
                        .getInt());

        if (count != 0
                && credential.getSignCount() != 0
                && count <= credential.getSignCount()) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Passkey counter check failed");
        }

        try {

            byte[] clientHash = sha256(decode(clientData));

            byte[] signed = new byte[
                    authData.length + clientHash.length];

            System.arraycopy(
                    authData,
                    0,
                    signed,
                    0,
                    authData.length);

            System.arraycopy(
                    clientHash,
                    0,
                    signed,
                    authData.length,
                    clientHash.length);

            String algorithm = credential.getAlgorithm();

            PublicKey key = KeyFactory.getInstance(
                            "ES256".equals(algorithm) ? "EC" : "RSA")
                    .generatePublic(
                            new X509EncodedKeySpec(
                                    Base64.getDecoder().decode(
                                            credential.getPublicKey())));

            Signature verifier = Signature.getInstance(
                    "ES256".equals(algorithm)
                            ? "SHA256withECDSA"
                            : "SHA256withRSA");

            verifier.initVerify(key);
            verifier.update(signed);

            if (!verifier.verify(decode(signature))) {
                invalid();
            }

        } catch (ResponseStatusException ex) {

            throw ex;

        } catch (Exception ex) {

            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Passkey signature is invalid");
        }

        credential.setSignCount(
                Math.max(count, credential.getSignCount()));

        credential.setLastUsedAt(LocalDateTime.now());

        user.setFailedLoginAttempts(0);
        user.setLockedUntil(null);

        return user;
    }

    // ---------------------------------------------------------
    // List registered passkeys
    // ---------------------------------------------------------

    @Transactional(readOnly = true)
    public List<Map<String, Object>> list(Long userId) {

        return credentials.findAllByUser_IdOrderByCreatedAtDesc(userId)
                .stream()
                .map(c -> Map.<String, Object>of(
                        "id", c.getId(),
                        "label", c.getLabel() == null
                                ? "Passkey"
                                : c.getLabel(),
                        "createdAt", c.getCreatedAt(),
                        "lastUsedAt", c.getLastUsedAt() == null
                                ? ""
                                : c.getLastUsedAt(),
                        "algorithm", c.getAlgorithm()))
                .toList();
    }

    // ---------------------------------------------------------
    // Remove passkey
    // ---------------------------------------------------------

    @Transactional
    public void remove(
            Long userId,
            Long credentialId,
            String currentPassword,
            PasswordEncoder encoder) {

        User user = userForUpdate(userId);

        if (user.getPasswordHash() == null
                || !encoder.matches(
                        currentPassword,
                        user.getPasswordHash())) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Current password is incorrect");
        }

        Optional<WebAuthnCredential> existing =
                credentials.findByIdAndUser_Id(
                        credentialId,
                        userId);

        if (existing.isEmpty()) {
            throw new ResponseStatusException(
                    HttpStatus.NOT_FOUND,
                    "Passkey not found");
        }

        if (credentials.countByUser_Id(userId) <= 1
                && !user.isTotpEnabled()
                && !user.isEmailOtpEnabled()
                && !user.isSmsOtpEnabled()
                && !user.isLocalPasswordSet()) {

            throw new ResponseStatusException(
                    HttpStatus.CONFLICT,
                    "Cannot remove the only available sign-in method");
        }

        credentials.deleteByIdAndUser_Id(
                credentialId,
                userId);
    }

    // ---------------------------------------------------------
    // Challenge creation
    // ---------------------------------------------------------

    private String newChallenge(User user, String purpose) {

        LocalDateTime now = LocalDateTime.now();

        challenges.findAllByUser_IdAndPurposeAndConsumedAtIsNull(
                        user.getId(),
                        purpose)
                .forEach(existing -> existing.setConsumedAt(now));

        byte[] bytes = new byte[32];
        random.nextBytes(bytes);

        String challenge = b64(bytes);

        WebAuthnChallenge row = new WebAuthnChallenge();

        row.setUser(user);
        row.setPurpose(purpose);
        row.setChallenge(challenge);
        row.setExpiresAt(now.plusMinutes(5));

        challenges.save(row);

        return challenge;
    }

    // ---------------------------------------------------------
    // Verify client data
    // ---------------------------------------------------------

    private JsonNode verifyClientData(
            String encoded,
            String expectedType) {

        try {

            byte[] bytes = decode(encoded);

            JsonNode data = json.readTree(bytes);

            if (data == null
                    || !expectedType.equals(
                            data.path("type").asText())
                    || !origin().equals(
                            data.path("origin").asText())
                    || data.path("crossOrigin").asBoolean(false)) {

                invalid();
            }

            return data;

        } catch (ResponseStatusException ex) {

            throw ex;

        } catch (Exception ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid WebAuthn client data");
        }
    }

    // ---------------------------------------------------------
    // Consume challenge
    // ---------------------------------------------------------

    private void consumeChallenge(
            User user,
            String purpose,
            String provided) {

        WebAuthnChallenge challenge =
                challenges.findFirstByUser_IdAndPurposeAndConsumedAtIsNullOrderByCreatedAtDescIdDesc(
                                user.getId(),
                                purpose)
                        .orElseThrow(() -> new ResponseStatusException(
                                HttpStatus.BAD_REQUEST,
                                "Passkey challenge is missing or expired"));

        if (!challenge.getExpiresAt().isAfter(LocalDateTime.now())
                || provided == null
                || !MessageDigest.isEqual(
                        challenge.getChallenge().getBytes(
                                StandardCharsets.US_ASCII),
                        provided.getBytes(
                                StandardCharsets.US_ASCII))) {

            invalid();
        }

        challenge.setConsumedAt(LocalDateTime.now());
    }

    // ---------------------------------------------------------
    // Convert COSE public key
    // ---------------------------------------------------------

    private KeyMaterial publicKeyFromCose(
            Map<?, ?> cose) throws Exception {

        int kty = number(cose.get(1L));
        int alg = number(cose.get(3L));

        if (kty == 2
                && alg == -7
                && number(cose.get(-1L)) == 1) {

            byte[] x = bytes(cose.get(-2L));
            byte[] y = bytes(cose.get(-3L));

            if (x.length != 32 || y.length != 32) {
                throw new IllegalArgumentException(
                        "Invalid EC public key coordinates");
            }

            AlgorithmParameters parameters =
                    AlgorithmParameters.getInstance("EC");

            parameters.init(
                    new ECGenParameterSpec("secp256r1"));

            ECParameterSpec ec =
                    parameters.getParameterSpec(
                            ECParameterSpec.class);

            PublicKey key = KeyFactory.getInstance("EC")
                    .generatePublic(
                            new ECPublicKeySpec(
                                    new java.security.spec.ECPoint(
                                            new BigInteger(1, x),
                                            new BigInteger(1, y)),
                                    ec));

            return new KeyMaterial(key, "ES256");
        }

        if (kty == 3 && alg == -257) {

            byte[] n = bytes(cose.get(-1L));
            byte[] e = bytes(cose.get(-2L));

            if (n.length < 256 || e.length == 0) {
                throw new IllegalArgumentException(
                        "Invalid RSA public key");
            }

            PublicKey key = KeyFactory.getInstance("RSA")
                    .generatePublic(
                            new RSAPublicKeySpec(
                                    new BigInteger(1, n),
                                    new BigInteger(1, e)));

            return new KeyMaterial(key, "RS256");
        }

        throw new IllegalArgumentException(
                "Unsupported COSE public key");
    }

    private int number(Object value) {

        if (!(value instanceof Number n)) {
            throw new IllegalArgumentException(
                    "Invalid COSE integer");
        }

        return Math.toIntExact(n.longValue());
    }

    private byte[] bytes(Object value) {

        if (!(value instanceof byte[] data)) {
            throw new IllegalArgumentException(
                    "Invalid COSE byte string");
        }

        return data;
    }

    // ---------------------------------------------------------
    // CBOR reader
    // ---------------------------------------------------------

    private static final class CborReader {

        private final byte[] data;
        private int position;

        private CborReader(byte[] data) {
            this.data = data;
        }

        private Object read() {

            if (position >= data.length) {
                throw new IllegalArgumentException(
                        "Unexpected end of CBOR");
            }

            int initial = data[position++] & 0xff;
            int major = initial >>> 5;
            int additional = initial & 31;

            long length = readLength(additional);

            return switch (major) {

                case 0 -> length;

                case 1 -> -1L - length;

                case 2 -> readBytes(length);

                case 3 -> new String(
                        readBytes(length),
                        StandardCharsets.UTF_8);

                case 4 -> {
                    List<Object> values = new ArrayList<>();

                    for (long i = 0; i < length; i++) {
                        values.add(read());
                    }

                    yield values;
                }

                case 5 -> {
                    Map<Object, Object> values =
                            new LinkedHashMap<>();

                    for (long i = 0; i < length; i++) {
                        values.put(read(), read());
                    }

                    yield values;
                }

                case 7 -> {
                    if (additional == 20) {
                        yield Boolean.FALSE;
                    }

                    if (additional == 21) {
                        yield Boolean.TRUE;
                    }

                    if (additional == 22) {
                        yield null;
                    }

                    throw new IllegalArgumentException(
                            "Unsupported CBOR simple value");
                }

                default -> throw new IllegalArgumentException(
                        "Unsupported CBOR major type");
            };
        }

        private long readLength(int additional) {

            if (additional < 24) {
                return additional;
            }

            if (additional == 24) {
                return readUnsigned(1);
            }

            if (additional == 25) {
                return readUnsigned(2);
            }

            if (additional == 26) {
                return readUnsigned(4);
            }

            if (additional == 27) {
                return readUnsigned(8);
            }

            throw new IllegalArgumentException(
                    "Indefinite CBOR values are not accepted");
        }

        private long readUnsigned(int count) {

            if (position + count > data.length) {
                throw new IllegalArgumentException(
                        "Truncated CBOR value");
            }

            long value = 0;

            for (int i = 0; i < count; i++) {
                value = (value << 8)
                        | (data[position++] & 0xffL);
            }

            return value;
        }

        private boolean hasRemaining() {
            return position != data.length;
        }

        private byte[] readBytes(long count) {

            if (count < 0
                    || count > Integer.MAX_VALUE
                    || position + count > data.length) {

                throw new IllegalArgumentException(
                        "Invalid CBOR byte length");
            }

            byte[] result = Arrays.copyOfRange(
                    data,
                    position,
                    position + (int) count);

            position += (int) count;

            return result;
        }
    }

    // ---------------------------------------------------------
    // Configuration helpers
    // ---------------------------------------------------------

    private String rpId() {

        if (configuredRpId != null
                && !configuredRpId.isBlank()) {

            return configuredRpId;
        }

        String host = URI.create(frontendUrl).getHost();

        if (host == null || host.isBlank()) {
            throw new IllegalStateException(
                    "Invalid WebAuthn frontend URL");
        }

        return host;
    }

    private String origin() {

        URI uri = URI.create(frontendUrl);

        if (uri.getScheme() == null
                || uri.getAuthority() == null) {

            throw new IllegalStateException(
                    "Invalid WebAuthn frontend URL");
        }

        return uri.getScheme() + "://" + uri.getAuthority();
    }

    private User userForUpdate(Long id) {

        User user = users.findByIdForUpdate(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND));

        if (user.getAccountStatus()
                != com.electronics.backend.enums.AccountStatus.ACTIVE) {

            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN,
                    "Account is not active");
        }

        return user;
    }

    private byte[] decode(String value) {

        try {

            if (value == null || value.isBlank()) {
                throw new IllegalArgumentException(
                        "Empty Base64 value");
            }

            return Base64.getUrlDecoder().decode(value);

        } catch (Exception ex) {

            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST,
                    "Invalid WebAuthn encoding");
        }
    }

    private String b64(byte[] value) {

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(value);
    }

    // FIXED: No checked exception escapes this method.
    private byte[] sha256(byte[] value) {

        try {

            return MessageDigest.getInstance("SHA-256")
                    .digest(value);

        } catch (java.security.NoSuchAlgorithmException ex) {

            throw new IllegalStateException(
                    "SHA-256 algorithm is unavailable",
                    ex);
        }
    }

    private String cleanLabel(String value) {

        String label = value == null
                ? "Passkey"
                : value.trim();

        if (label.isBlank()) {
            label = "Passkey";
        }

        return label.length() > 80
                ? label.substring(0, 80)
                : label;
    }

    private void invalid() {

        throw new ResponseStatusException(
                HttpStatus.BAD_REQUEST,
                "Passkey verification failed");
    }

    private record KeyMaterial(
            PublicKey key,
            String algorithm) {
    }
}
