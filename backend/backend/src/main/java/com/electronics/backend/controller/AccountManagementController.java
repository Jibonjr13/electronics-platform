package com.electronics.backend.controller;

import com.electronics.backend.service.AccountManagementService;
import com.electronics.backend.service.ExternalAccountLinkService;
import com.electronics.backend.dto.ExternalAccountLinkRequest;
import com.electronics.backend.repository.UserRepository;
import com.electronics.backend.entity.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/account")
@PreAuthorize("isAuthenticated()")
public class AccountManagementController {
    private final AccountManagementService service;
    private final UserRepository users;
    private final ExternalAccountLinkService externalLinks;
    private final com.electronics.backend.service.WebAuthnService webAuthn;
    private final org.springframework.security.crypto.password.PasswordEncoder passwordEncoder;
    public AccountManagementController(AccountManagementService service, UserRepository users, ExternalAccountLinkService externalLinks, com.electronics.backend.service.WebAuthnService webAuthn, org.springframework.security.crypto.password.PasswordEncoder passwordEncoder) { this.service = service; this.users = users; this.externalLinks = externalLinks; this.webAuthn = webAuthn; this.passwordEncoder = passwordEncoder; }
    private Long userId(Jwt jwt) { return users.findByEmail(jwt.getSubject()).map(User::getId).orElseThrow(() -> new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.UNAUTHORIZED)); }
    private Long currentSessionId(Jwt jwt) { Object claim = jwt.getClaim("sid"); return claim instanceof Number n ? n.longValue() : null; }

    public record ProfileUpdate(@NotBlank @Size(max=100) String name, @Size(max=20) String phone,
            @NotBlank @Size(min=3,max=40) @Pattern(regexp="[A-Za-z0-9_]+") String username, @Size(max=500) String avatarUrl) { }
    public record ThemeUpdate(@NotBlank String theme) { }
    public record EmailChangeRequest(@NotBlank String newEmail, @NotBlank String currentPassword) { }
    public record OtpRequest(@NotBlank @Pattern(regexp="\\d{6}") String code) { }
    public record TotpSetupRequest(@NotBlank String currentPassword) { }
    public record TotpDisableRequest(@NotBlank String currentPassword, @NotBlank @Pattern(regexp="\\d{6}") String code) { }
    public record PasswordRequest(@NotBlank String currentPassword) { }
    public record ProviderDisconnect(@NotBlank String currentPassword) { }
    public record SecondFactorSetup(@NotBlank String channel, @NotBlank String currentPassword) { }
    public record SecondFactorConfirm(@NotBlank String channel, @NotBlank @Pattern(regexp="\\d{6}") String code) { }

    @PutMapping("/profile") public ResponseEntity<Void> profile(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ProfileUpdate request) { service.updateProfile(userId(jwt), request.name(), request.phone(), request.username(), request.avatarUrl()); return ResponseEntity.noContent().build(); }
    @PutMapping("/appearance") public ResponseEntity<Void> appearance(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ThemeUpdate request) { service.updateTheme(userId(jwt), request.theme()); return ResponseEntity.noContent().build(); }
    @PostMapping("/email-change") public ResponseEntity<Void> requestEmailChange(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody EmailChangeRequest request) { service.requestEmailChange(userId(jwt), request.newEmail(), request.currentPassword()); return ResponseEntity.accepted().build(); }
    @PostMapping("/email-change/verify") public ResponseEntity<Void> verifyEmailChange(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OtpRequest request) { service.confirmEmailChange(userId(jwt), request.code()); return ResponseEntity.noContent().build(); }
    @GetMapping("/sessions") public List<AccountManagementService.SessionView> sessions(@AuthenticationPrincipal Jwt jwt) { return service.sessions(userId(jwt), currentSessionId(jwt)); }
    @DeleteMapping("/sessions/{id}") public ResponseEntity<Void> revokeSession(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id) { service.revokeSession(userId(jwt), id, currentSessionId(jwt)); return ResponseEntity.noContent().build(); }
    @PostMapping("/sessions/revoke-others") public Map<String,Integer> revokeOthers(@AuthenticationPrincipal Jwt jwt) { return Map.of("revoked", service.revokeOtherSessions(userId(jwt), currentSessionId(jwt))); }
    @GetMapping("/connections") public Map<String,List<String>> connections(@AuthenticationPrincipal Jwt jwt) { return Map.of("linked", service.linkedProviders(userId(jwt))); }
    @DeleteMapping("/connections/{provider}") public ResponseEntity<Void> unlink(@AuthenticationPrincipal Jwt jwt, @PathVariable String provider, @Valid @RequestBody ProviderDisconnect request) { service.unlinkProvider(userId(jwt), provider, request.currentPassword()); return ResponseEntity.noContent().build(); }
    public record GithubDeviceRequest(@NotBlank String deviceCode, @NotBlank String currentPassword) { }
    @PostMapping("/connections/github/device")
    public Map<String,Object> beginGithubDevice(@AuthenticationPrincipal Jwt jwt) { return externalLinks.beginGithubDeviceAuthorization(jwt.getSubject()); }
    @PostMapping("/connections/github/device/complete")
    public Map<String,Boolean> completeGithubDevice(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody GithubDeviceRequest request) {
        return Map.of("linked", externalLinks.completeGithubDeviceAuthorization(jwt.getSubject(), request.currentPassword(), request.deviceCode()));
    }

    @PostMapping("/connections/github")
    public ResponseEntity<Void> linkGithub(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExternalAccountLinkRequest request) {
        externalLinks.linkGithub(jwt.getSubject(), request.credential(), request.currentPassword()); return ResponseEntity.noContent().build();
    }
    @PostMapping("/connections/apple")
    public ResponseEntity<Void> linkApple(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody ExternalAccountLinkRequest request) {
        externalLinks.linkApple(jwt.getSubject(), request.credential(), request.nonce(), request.currentPassword()); return ResponseEntity.noContent().build();
    }

    public record PasskeyOptionsRequest(@NotBlank @Size(max=72) String currentPassword) { }
    public record PasskeyRegistrationRequest(@NotBlank @Size(max=2000) String credentialId, @NotBlank @Size(max=4096) String clientDataJson, @NotBlank @Size(max=12000) String attestationObject, @Size(max=80) String label) { }
    @GetMapping("/passkeys")
    public List<Map<String,Object>> passkeys(@AuthenticationPrincipal Jwt jwt) { return webAuthn.list(userId(jwt)); }
    @PostMapping("/passkeys/registration/options")
    public Map<String,Object> passkeyRegistrationOptions(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasskeyOptionsRequest request) { return webAuthn.registrationOptions(userId(jwt),request.currentPassword()); }
    @PostMapping("/passkeys/registration/verify")
    public ResponseEntity<Void> completePasskeyRegistration(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasskeyRegistrationRequest request) {
        webAuthn.completeRegistration(userId(jwt),request.credentialId(),request.clientDataJson(),request.attestationObject(),request.label()); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/passkeys/{id}")
    public ResponseEntity<Void> removePasskey(@AuthenticationPrincipal Jwt jwt, @PathVariable Long id, @Valid @RequestBody PasswordRequest request) {
        webAuthn.remove(userId(jwt),id,request.currentPassword(),passwordEncoder); return ResponseEntity.noContent().build();
    }

    @PostMapping("/two-factor/totp/setup") public AccountManagementService.TotpSetup setupTotp(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TotpSetupRequest request) { return service.beginTotp(userId(jwt), request.currentPassword()); }
    @PostMapping("/two-factor/totp/confirm") public ResponseEntity<Void> confirmTotp(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody OtpRequest request) { service.confirmTotp(userId(jwt), request.code()); return ResponseEntity.noContent().build(); }
    @DeleteMapping("/two-factor/totp") public ResponseEntity<Void> disableTotp(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody TotpDisableRequest request) { service.disableTotp(userId(jwt), request.currentPassword(), request.code()); return ResponseEntity.noContent().build(); }
    @PostMapping("/two-factor/otp/request")
    public ResponseEntity<Void> requestOtpSetup(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SecondFactorSetup request) {
        service.requestSecondFactorSetup(userId(jwt), request.channel(), request.currentPassword()); return ResponseEntity.accepted().build();
    }
    @PostMapping("/two-factor/otp/confirm")
    public ResponseEntity<Void> confirmOtpSetup(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody SecondFactorConfirm request) {
        service.confirmSecondFactorSetup(userId(jwt), request.channel(), request.code()); return ResponseEntity.noContent().build();
    }
    @DeleteMapping("/two-factor/otp/{channel}")
    public ResponseEntity<Void> disableOtp(@AuthenticationPrincipal Jwt jwt, @PathVariable String channel, @Valid @RequestBody PasswordRequest request) {
        service.disableSecondFactor(userId(jwt), channel, request.currentPassword()); return ResponseEntity.noContent().build();
    }

    @PostMapping("/deactivation") public ResponseEntity<Void> deactivate(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordRequest request) { service.requestDeactivation(userId(jwt), request.currentPassword()); return ResponseEntity.noContent().build(); }
    @PostMapping("/deletion-request") public ResponseEntity<Void> requestDeletion(@AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordRequest request) { service.requestDeletion(userId(jwt), request.currentPassword()); return ResponseEntity.accepted().build(); }
}
