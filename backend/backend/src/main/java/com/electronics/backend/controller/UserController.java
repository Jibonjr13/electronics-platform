package com.electronics.backend.controller;

import com.electronics.backend.dto.ChangePasswordRequest;
import com.electronics.backend.dto.EmailVerificationRequest;
import com.electronics.backend.dto.EmailVerificationResponse;
import com.electronics.backend.dto.ResendVerificationOtpRequest;
import com.electronics.backend.dto.UserRegistrationRequest;
import com.electronics.backend.dto.UserResponse;
import com.electronics.backend.dto.PublicUserProfileResponse;
import com.electronics.backend.dto.UserUpdateRequest;

import com.electronics.backend.service.EmailVerificationTokenService;
import com.electronics.backend.service.PasswordService;
import com.electronics.backend.service.UserService;

import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;

import jakarta.validation.Valid;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/users")
public class UserController {

    private final UserService userService;
    private final EmailVerificationTokenService emailVerificationTokenService;
    private final PasswordService passwordService;

    public UserController(
            UserService userService,
            EmailVerificationTokenService emailVerificationTokenService,
            PasswordService passwordService
    ) {
        this.userService = userService;
        this.emailVerificationTokenService = emailVerificationTokenService;
        this.passwordService = passwordService;
    }

    // Register
    @PostMapping("/register")
    public ResponseEntity<UserResponse> registerUser(
            @Valid @RequestBody UserRegistrationRequest request
    ) {

        UserResponse response = userService.registerUser(request);

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(response);
    }

    // Verify email using 6-digit OTP
    @PostMapping("/verify-email")
    public ResponseEntity<EmailVerificationResponse> verifyEmail(
            @Valid @RequestBody EmailVerificationRequest request
    ) {

        emailVerificationTokenService.verifyEmail(
                request.email(),
                request.otp()
        );

        return ResponseEntity.ok(
                new EmailVerificationResponse(
                        "Email verified successfully. Your account is now active."
                )
        );
    }

    // Resend email verification OTP
    @PostMapping("/resend-verification-otp")
    public ResponseEntity<EmailVerificationResponse> resendVerificationOtp(
            @Valid @RequestBody ResendVerificationOtpRequest request
    ) {

        emailVerificationTokenService.resendVerificationOtp(
                request.email()
        );

        return ResponseEntity.ok(
                new EmailVerificationResponse(
                        "If the account requires verification, a code will be sent shortly."
                )
        );
    }

    // Get Current Authenticated User Profile
    @PreAuthorize("isAuthenticated()")
    @GetMapping("/me")
    public ResponseEntity<UserResponse> getCurrentUser(
            @AuthenticationPrincipal Jwt jwt
    ) {

        UserResponse response = userService.getCurrentUser(
                jwt.getSubject()
        );

        return ResponseEntity.ok(response);
    }

    @GetMapping("/public/username/{username}")
    public ResponseEntity<PublicUserProfileResponse> getPublicProfileByUsername(
            @PathVariable String username
    ) {
        return ResponseEntity.ok(userService.getPublicProfileByUsername(username));
    }

    // Private account lookup: customers may access only their own account;
    // admins may access another account for authorized administration.
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    @GetMapping("/{id}")
    public ResponseEntity<UserResponse> getUserById(
            @PathVariable Long id,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {
        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN")
                );

        return ResponseEntity.ok(
                userService.getUserById(id, jwt.getSubject(), isAdmin)
        );
    }

    // Update User
    @PreAuthorize("hasAnyRole('CUSTOMER', 'ADMIN')")
    @PutMapping("/{id}")
    public ResponseEntity<UserResponse> updateUser(
            @PathVariable Long id,
            @Valid @RequestBody UserUpdateRequest request,
            @AuthenticationPrincipal Jwt jwt,
            Authentication authentication
    ) {

        boolean isAdmin = authentication.getAuthorities()
                .stream()
                .anyMatch(authority ->
                        authority.getAuthority().equals("ROLE_ADMIN")
                );

        UserResponse response = userService.updateUser(
                id,
                request,
                jwt.getSubject(),
                isAdmin
        );

        return ResponseEntity.ok(response);
    }

    // Change Password
    @PutMapping("/change-password")
    public ResponseEntity<Void> changePassword(
            @AuthenticationPrincipal Jwt jwt,
            @Valid @RequestBody ChangePasswordRequest request
    ) {

        passwordService.changePassword(
                jwt.getSubject(),
                request
        );

        return ResponseEntity.noContent().build();
    }
}