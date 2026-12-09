package com.electronics.backend.controller;

import com.electronics.backend.dto.BrowserAuthResponse;
import com.electronics.backend.dto.LoginRequest;
import com.electronics.backend.dto.LoginResponse;
import com.electronics.backend.dto.RefreshTokenRequest;
import com.electronics.backend.dto.RefreshTokenResponse;

import com.electronics.backend.service.LoginService;
import com.electronics.backend.service.LogoutService;
import com.electronics.backend.service.RefreshTokenService;

import jakarta.validation.Valid;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;

import org.springframework.security.web.csrf.CsrfToken;

import org.springframework.web.bind.annotation.*;

import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;

@RestController
@RequestMapping("/api/auth/browser")
public class BrowserAuthController {

    private static final String REFRESH_COOKIE_NAME = "REFRESH_TOKEN";

    private static final String COOKIE_PATH = "/api/auth/browser";

    private static final Duration REFRESH_COOKIE_MAX_AGE =
            Duration.ofDays(30);

    private final LoginService loginService;
    private final RefreshTokenService refreshTokenService;
    private final LogoutService logoutService;

    @Value("${app.security.browser-cookie.secure:true}")
    private boolean secureCookie;

    public BrowserAuthController(
            LoginService loginService,
            RefreshTokenService refreshTokenService,
            LogoutService logoutService
    ) {
        this.loginService = loginService;
        this.refreshTokenService = refreshTokenService;
        this.logoutService = logoutService;
    }

    @GetMapping("/csrf")
    public ResponseEntity<CsrfTokenResponse> csrf(CsrfToken csrfToken) {

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .body(
                        new CsrfTokenResponse(
                                csrfToken.getToken(),
                                csrfToken.getHeaderName(),
                                csrfToken.getParameterName()
                        )
                );
    }

    @PostMapping("/login")
    public ResponseEntity<BrowserAuthResponse> login(
            @Valid @RequestBody LoginRequest request
    ) {

        LoginResponse loginResponse = loginService.login(request);

        ResponseCookie refreshCookie = createRefreshCookie(
                loginResponse.refreshToken()
        );

        BrowserAuthResponse response = new BrowserAuthResponse(
                loginResponse.accessToken(),
                loginResponse.tokenType(),
                loginResponse.expiresIn()
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshCookie.toString()
                )
                .body(response);
    }

    @PostMapping("/refresh")
    public ResponseEntity<BrowserAuthResponse> refresh(
            @CookieValue(
                    name = REFRESH_COOKIE_NAME,
                    required = false
            ) String refreshToken
    ) {

        if (refreshToken == null || refreshToken.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.UNAUTHORIZED,
                    "Refresh token is missing"
            );
        }

        RefreshTokenResponse refreshResponse =
                refreshTokenService.refresh(
                        new RefreshTokenRequest(refreshToken)
                );

        ResponseCookie refreshCookie = createRefreshCookie(
                refreshResponse.refreshToken()
        );

        BrowserAuthResponse response = new BrowserAuthResponse(
                refreshResponse.accessToken(),
                refreshResponse.tokenType(),
                refreshResponse.expiresIn()
        );

        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.SET_COOKIE,
                        refreshCookie.toString()
                )
                .body(response);
    }

    @PostMapping("/logout")
    public ResponseEntity<Void> logout(
            @CookieValue(
                    name = REFRESH_COOKIE_NAME,
                    required = false
            ) String refreshToken
    ) {

        if (refreshToken != null && !refreshToken.isBlank()) {
            logoutService.logout(
                    new RefreshTokenRequest(refreshToken)
            );
        }

        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(
                        HttpHeaders.SET_COOKIE,
                        clearRefreshCookie().toString()
                )
                .build();
    }

    private ResponseCookie createRefreshCookie(String refreshToken) {

        return ResponseCookie
                .from(REFRESH_COOKIE_NAME, refreshToken)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(REFRESH_COOKIE_MAX_AGE)
                .build();
    }

    private ResponseCookie clearRefreshCookie() {

        return ResponseCookie
                .from(REFRESH_COOKIE_NAME, "")
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path(COOKIE_PATH)
                .maxAge(Duration.ZERO)
                .build();
    }

    public record CsrfTokenResponse(
            String token,
            String headerName,
            String parameterName
    ) {
    }
}