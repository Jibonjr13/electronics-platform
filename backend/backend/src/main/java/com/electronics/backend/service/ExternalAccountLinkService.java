package com.electronics.backend.service;

import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserAuthProvider;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.UserAuthProviderRepository;
import com.electronics.backend.repository.UserRepository;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtException;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.util.List;
import java.util.Map;

@Service
public class ExternalAccountLinkService {
    private final UserRepository users;
    private final UserAuthProviderRepository providers;
    private final PasswordEncoder passwordEncoder;
    private final AuthRateLimitService rateLimits;
    private final RestClient github = RestClient.builder().baseUrl("https://api.github.com").build();

    @Value("${app.security.github.client-id:}") private String githubClientId;
    @Value("${app.security.apple.client-id:}") private String appleClientId;
    @Value("${app.security.apple.jwk-set-uri:https://appleid.apple.com/auth/keys}") private String appleJwkSetUri;

    public ExternalAccountLinkService(UserRepository users, UserAuthProviderRepository providers, PasswordEncoder passwordEncoder, AuthRateLimitService rateLimits) {
        this.users = users; this.providers = providers; this.passwordEncoder = passwordEncoder; this.rateLimits = rateLimits;
    }

    public Map<String, Object> beginGithubDeviceAuthorization(String email) {
        if (!rateLimits.allowRequest("GITHUB_DEVICE_BEGIN:" + email, 3, java.time.Duration.ofHours(1), java.time.Duration.ofHours(1))) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many GitHub linking attempts");
        if (githubClientId == null || githubClientId.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "GitHub linking is not configured");
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>(); body.add("client_id", githubClientId); body.add("scope", "read:user user:email");
        Map<?, ?> response = RestClient.create("https://github.com").post().uri("/login/device/code")
            .header(HttpHeaders.ACCEPT, "application/json").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body).retrieve().body(Map.class);
        if (response == null || response.get("device_code") == null || response.get("user_code") == null || response.get("verification_uri") == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Unable to start GitHub authorization");
        return Map.of("deviceCode", response.get("device_code"), "userCode", response.get("user_code"),
            "verificationUri", response.get("verification_uri"), "interval", (response.containsKey("interval") ? response.get("interval") : 5), "expiresIn", (response.containsKey("expires_in") ? response.get("expires_in") : 900));
    }

    @Transactional
    public boolean completeGithubDeviceAuthorization(String email, String currentPassword, String deviceCode) {
        if (deviceCode == null || !rateLimits.allowRequest("GITHUB_DEVICE_POLL:" + deviceCode, 15, java.time.Duration.ofMinutes(1), java.time.Duration.ofMinutes(1))) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "GitHub authorization polling is rate limited");
        if (githubClientId == null || githubClientId.isBlank() || deviceCode == null || deviceCode.isBlank()) throw badCredential();
        MultiValueMap<String, String> body = new LinkedMultiValueMap<>(); body.add("client_id", githubClientId);
        body.add("device_code", deviceCode); body.add("grant_type", "urn:ietf:params:oauth:grant-type:device_code");
        Map<?, ?> response = RestClient.create("https://github.com").post().uri("/login/oauth/access_token")
            .header(HttpHeaders.ACCEPT, "application/json").contentType(MediaType.APPLICATION_FORM_URLENCODED).body(body).retrieve().body(Map.class);
        if (response == null) throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "GitHub authorization response was empty");
        Object token = response.get("access_token");
        if (token == null) {
            String error = String.valueOf(response.get("error"));
            if ("authorization_pending".equals(error) || "slow_down".equals(error)) return false;
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "GitHub authorization expired or was denied");
        }
        linkGithub(email, String.valueOf(token), currentPassword);
        rateLimits.clearAttempts("GITHUB_DEVICE_BEGIN:" + email);
        rateLimits.clearAttempts("GITHUB_DEVICE_POLL:" + deviceCode);
        return true;
    }

    @Transactional
    public void linkGithub(String email, String accessToken, String currentPassword) {
        if (!rateLimits.allowRequest("GITHUB_LINK:" + email, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15))) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many GitHub linking attempts");
        if (accessToken == null || accessToken.isBlank()) throw badCredential();
        Map<?, ?> identity = github.get().uri("/user").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .header(HttpHeaders.ACCEPT, "application/vnd.github+json").retrieve().body(Map.class);
        if (identity == null || identity.get("id") == null) throw badCredential();
        List<?> emails = github.get().uri("/user/emails").header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
            .header(HttpHeaders.ACCEPT, "application/vnd.github+json").retrieve().body(List.class);
        String verifiedEmail = null;
        if (emails != null) for (Object item : emails) {
            if (item instanceof Map<?, ?> entry && Boolean.TRUE.equals(entry.get("verified")) && Boolean.TRUE.equals(entry.get("primary"))) {
                verifiedEmail = String.valueOf(entry.get("email")); break;
            }
        }
        if (verifiedEmail == null && emails != null) for (Object item : emails) {
            if (item instanceof Map<?, ?> entry && Boolean.TRUE.equals(entry.get("verified"))) { verifiedEmail = String.valueOf(entry.get("email")); break; }
        }
        link(email, "GITHUB", String.valueOf(identity.get("id")), verifiedEmail, currentPassword);
        rateLimits.clearAttempts("GITHUB_LINK:" + email);
    }

    @Transactional
    public void linkApple(String email, String identityToken, String nonce, String currentPassword) {
        if (!rateLimits.allowRequest("APPLE_LINK:" + email, 5, java.time.Duration.ofMinutes(15), java.time.Duration.ofMinutes(15))) throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS, "Too many Apple linking attempts");
        if (appleClientId == null || appleClientId.isBlank()) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Apple sign-in is not configured");
        try {
            JwtDecoder decoder = NimbusJwtDecoder.withJwkSetUri(appleJwkSetUri).build();
            Jwt token = decoder.decode(identityToken);
            if (token.getIssuer() == null || !"https://appleid.apple.com".equals(token.getIssuer().toString())
                || !token.getAudience().contains(appleClientId)
                || nonce == null || nonce.isBlank() || !nonce.equals(token.getClaimAsString("nonce"))
                || token.getExpiresAt() == null || !token.getExpiresAt().isAfter(java.time.Instant.now())) throw badCredential();
            Object verifiedClaim = token.getClaims().get("email_verified");
            boolean verified = Boolean.TRUE.equals(verifiedClaim) || "true".equalsIgnoreCase(String.valueOf(verifiedClaim));
            if (!verified) throw badCredential();
            link(email, "APPLE", token.getSubject(), token.getClaimAsString("email"), currentPassword);
            rateLimits.clearAttempts("APPLE_LINK:" + email);
        } catch (JwtException ex) { throw badCredential(); }
    }

    private void link(String email, String provider, String subject, String providerEmail, String currentPassword) {
        User user = users.findByEmailForUpdate(email).orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED));
        if (user.getAccountStatus() != AccountStatus.ACTIVE) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Account is not active");
        if (user.getPasswordHash() == null || !passwordEncoder.matches(currentPassword, user.getPasswordHash())) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Current password is incorrect");
        if (subject == null || subject.isBlank() || providerEmail == null || providerEmail.isBlank()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "A verified provider email is required to link this account");
        var bySubject = providers.findByProviderAndProviderSubjectForUpdate(provider, subject);
        if (bySubject.isPresent()) {
            if (!bySubject.get().getUser().getId().equals(user.getId())) throw new ResponseStatusException(HttpStatus.CONFLICT, "This provider account is already linked to another user");
            bySubject.get().setProviderEmail(providerEmail); return;
        }
        if (providers.findByUserIdAndProviderForUpdate(user.getId(), provider).isPresent()) throw new ResponseStatusException(HttpStatus.CONFLICT, "A provider account of this type is already linked");
        UserAuthProvider record = new UserAuthProvider(); record.setUser(user); record.setProvider(provider); record.setProviderSubject(subject); record.setProviderEmail(providerEmail);
        try { providers.saveAndFlush(record); } catch (DataIntegrityViolationException ex) { throw new ResponseStatusException(HttpStatus.CONFLICT, "Provider account is already linked"); }
    }

    private ResponseStatusException badCredential() { return new ResponseStatusException(HttpStatus.BAD_REQUEST, "Provider credential is invalid or the provider email is not verified"); }
}
