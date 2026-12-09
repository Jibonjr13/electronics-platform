package com.electronics.backend.service;

import com.electronics.backend.dto.UserRegistrationRequest;
import com.electronics.backend.dto.UserResponse;
import com.electronics.backend.dto.PublicUserProfileResponse;
import com.electronics.backend.dto.UserUpdateRequest;

import com.electronics.backend.enums.AccountStatus;

import com.electronics.backend.entity.Role;
import com.electronics.backend.entity.User;

import com.electronics.backend.repository.RoleRepository;
import com.electronics.backend.repository.UserRepository;

import com.electronics.backend.exception.EmailAlreadyExistsException;
import com.electronics.backend.exception.UserNotFoundException;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailVerificationTokenService emailVerificationTokenService;

    public UserService(
            UserRepository userRepository,
            RoleRepository roleRepository,
            PasswordEncoder passwordEncoder,
            EmailVerificationTokenService emailVerificationTokenService
    ) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailVerificationTokenService = emailVerificationTokenService;
    }

    // =========================================================
    // 1. REGISTER USER
    // =========================================================

    @Transactional
    public UserResponse registerUser(UserRegistrationRequest request) {

        String email = request.email()
                .trim()
                .toLowerCase(Locale.ROOT);

        // Prevent duplicate email registration.
        if (userRepository.existsByEmail(email)) {
            throw new EmailAlreadyExistsException(
                    "Email already registered"
            );
        }

        // BCrypt supports a maximum of 72 password bytes.
        int passwordBytes = request.password()
                .getBytes(StandardCharsets.UTF_8)
                .length;

        if (passwordBytes > 72) {
            throw new IllegalArgumentException(
                    "Password exceeds BCrypt's 72-byte limit"
            );
        }

        // Only CUSTOMER role can be assigned during registration.
        Role customerRole = roleRepository.findByName("CUSTOMER")
                .orElseThrow(() ->
                        new IllegalStateException(
                                "CUSTOMER role not found"
                        )
                );

        User user = new User();

        user.setName(request.name().trim());
        user.setUsername("user-" + java.util.UUID.randomUUID().toString().substring(0, 12));
        user.setEmail(email);

        user.setPasswordHash(
                passwordEncoder.encode(request.password())
        );
        user.setLocalPasswordSet(true);

        user.setPhone(request.phone());

        user.setAccountStatus(
                AccountStatus.PENDING_VERIFICATION
        );

        user.setRoles(
                new HashSet<>(Set.of(customerRole))
        );

        User savedUser = userRepository.save(user);

        // Generate OTP and enqueue encrypted verification email.
        // If OTP/outbox creation fails, the registration transaction rolls back.
        emailVerificationTokenService.createVerificationOtp(savedUser);

        return toUserResponse(savedUser);
    }

    // =========================================================
    // 2. CONVERT USER ENTITY TO USER RESPONSE DTO
    // =========================================================

    public UserResponse toUserResponse(User user) {

        Set<String> roles = user.getRoles()
                .stream()
                .map(Role::getName)
                .collect(Collectors.toSet());

        return new UserResponse(
                user.getId(),
                user.getName(),
                user.getEmail(),
                user.getPhone(),
                user.getAccountStatus(),
                roles,
                user.getUsername(),
                user.getAvatarUrl(),
                user.getThemePreference(),
                user.isTotpEnabled(),
                user.isEmailOtpEnabled(),
                user.isSmsOtpEnabled(),
                user.isLocalPasswordSet(),
                user.getCreatedAt(),
                user.getEmailVerifiedAt()
        );
    }

    // =========================================================
    // 3. GET CURRENT AUTHENTICATED USER
    // =========================================================

    @Transactional(readOnly = true)
    public UserResponse getCurrentUser(String authenticatedEmail) {

        User user = userRepository.findByEmail(authenticatedEmail)
                .orElseThrow(() ->
                        new UserNotFoundException("User not found")
                );

        return toUserResponse(user);
    }

    // =========================================================
    // 4. GET PRIVATE USER ACCOUNT (CUSTOMER SELF / ADMIN ONLY)
    // =========================================================

    @Transactional(readOnly = true)
    public UserResponse getUserById(
            Long id,
            String authenticatedEmail,
            boolean isAdmin
    ) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        if (!isAdmin && !user.getEmail().equalsIgnoreCase(authenticatedEmail)) {
            throw new org.springframework.security.access.AccessDeniedException(
                    "You are not allowed to view this user's account"
            );
        }

        return toUserResponse(user);
    }

    // =========================================================
    // 5. GET PUBLIC PROFILE (PII-SAFE)
    // =========================================================

    @Transactional(readOnly = true)
    public PublicUserProfileResponse getPublicProfileByUsername(String username) {
        User user = userRepository.findByUsernameIgnoreCase(username)
                .orElseThrow(() -> new UserNotFoundException("User not found"));

        if (user.getAccountStatus() != AccountStatus.ACTIVE) {
            throw new UserNotFoundException("User not found");
        }

        return new PublicUserProfileResponse(
                user.getName(),
                user.getUsername(),
                user.getAvatarUrl(),
                user.getCreatedAt()
        );
    }

    // =========================================================
    // 6. UPDATE USER
    // =========================================================

    @Transactional
    public UserResponse updateUser(
            Long id,
            UserUpdateRequest request,
            String authenticatedEmail,
            boolean isAdmin
    ) {

        User user = userRepository.findById(id)
                .orElseThrow(() ->
                        new UserNotFoundException(
                                "User not found with id: " + id
                        )
                );

        if (!isAdmin && !user.getEmail().equals(authenticatedEmail)) {
            throw new AccessDeniedException(
                    "You are not allowed to update this user's information"
            );
        }

        user.setName(request.name().trim());

        String phone = request.phone();

        user.setPhone(
                phone == null || phone.isBlank()
                        ? null
                        : phone.trim()
        );

        User updatedUser = userRepository.save(user);

        return toUserResponse(updatedUser);
    }
}