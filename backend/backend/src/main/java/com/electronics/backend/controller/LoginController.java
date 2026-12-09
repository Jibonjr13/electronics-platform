package com.electronics.backend.controller;

import com.electronics.backend.dto.GoogleAccountLinkRequest;
import com.electronics.backend.dto.GoogleAuthRequest;
import com.electronics.backend.dto.GoogleAuthStatusResponse;
import com.electronics.backend.dto.LoginRequest;
import com.electronics.backend.dto.LoginResponse;
import com.electronics.backend.dto.RefreshTokenRequest;
import com.electronics.backend.dto.RefreshTokenResponse;

import com.electronics.backend.service.GoogleAuthService;
import com.electronics.backend.service.LoginService;
import com.electronics.backend.service.LogoutService;
import com.electronics.backend.service.RefreshTokenService;

import jakarta.validation.Valid;
import org.springframework.security.oauth2.jwt.Jwt;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class LoginController {

    private final LoginService loginService;
    private final RefreshTokenService refreshTokenService;
    private final LogoutService logoutService;
    private final GoogleAuthService googleAuthService;
    private final com.electronics.backend.service.WebAuthnLoginService webAuthnLoginService;

    public LoginController(
            LoginService loginService,
            RefreshTokenService refreshTokenService,
            LogoutService logoutService,
            GoogleAuthService googleAuthService,
            com.electronics.backend.service.WebAuthnLoginService webAuthnLoginService
    ) {
        this.loginService = loginService;
        this.refreshTokenService = refreshTokenService;
        this.logoutService = logoutService;
        this.googleAuthService = googleAuthService;
        this.webAuthnLoginService = webAuthnLoginService;
    }

    @PostMapping("/login")
    public ResponseEntity<LoginResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        return ResponseEntity.ok(
                loginService.login(request)
        );
    }

    public record PasskeyOptionsRequest(@jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Email String email) { }
    public record PasskeyVerifyRequest(@jakarta.validation.constraints.NotBlank String email,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=2000) String credentialId, @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=4096) String clientDataJson,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=4096) String authenticatorData, @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=4096) String signature) { }

    @PostMapping("/passkeys/options")
    public ResponseEntity<java.util.Map<String,Object>> passkeyOptions(@Valid @RequestBody PasskeyOptionsRequest request) {
        return ResponseEntity.ok(webAuthnLoginService.options(request.email()));
    }

    @PostMapping("/passkeys/verify")
    public ResponseEntity<LoginResponse> verifyPasskey(@Valid @RequestBody PasskeyVerifyRequest request) {
        return ResponseEntity.ok(webAuthnLoginService.verify(request.email(),request.credentialId(),request.clientDataJson(),request.authenticatorData(),request.signature()));
    }

    @PostMapping("/google")
    public ResponseEntity<LoginResponse> googleLogin(
            @Valid @RequestBody GoogleAuthRequest request
    ) {

        return ResponseEntity.ok(
                googleAuthService.authenticate(
                        request.idToken(),
                        request.totpCode(),
                        request.secondFactorMethod(),
                        request.secondFactorCode()
                )
        );
    }

    @PostMapping("/refresh")
    public ResponseEntity<RefreshTokenResponse> refresh(
            @Valid @RequestBody RefreshTokenRequest request
    ) {

        return ResponseEntity.ok(
                refreshTokenService.refresh(request)
        );
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @Valid @RequestBody RefreshTokenRequest request
    ) {

        logoutService.logout(request);

        return ResponseEntity.noContent().build();
    }

    @PostMapping("/logout-all")
    public ResponseEntity<Void> logoutAll(
            Authentication authentication
    ) {

        logoutService.logoutAll(authentication.getName());

        return ResponseEntity.noContent().build();
    }

        @PostMapping("/google/link")
        public ResponseEntity<Void> linkGoogleAccount(
                @AuthenticationPrincipal Jwt jwt,
                @Valid @RequestBody GoogleAccountLinkRequest request
        ) {
        googleAuthService.linkGoogleAccount(
                jwt.getSubject(),
                request.idToken(),
                request.currentPassword()
        );

        return ResponseEntity.noContent().build();
        }


        @GetMapping("/google/status")
        public ResponseEntity<GoogleAuthStatusResponse> getGoogleLinkStatus(
                @AuthenticationPrincipal Jwt jwt
        ) {

        return ResponseEntity.ok(
                googleAuthService.getGoogleLinkStatus(
                        jwt.getSubject()
                )
        );
        }



}