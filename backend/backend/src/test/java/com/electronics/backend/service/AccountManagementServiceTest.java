package com.electronics.backend.service;

import com.electronics.backend.entity.User;
import com.electronics.backend.entity.UserSession;
import com.electronics.backend.entity.UserAuthProvider;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.*;
import com.electronics.backend.security.EmailPayloadEncryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AccountManagementServiceTest {
    @Mock UserRepository users;
    @Mock UserSessionRepository sessions;
    @Mock UserAuthProviderRepository providers;
    @Mock EmailChangeTokenRepository emailTokens;
    @Mock EmailOutboxService outbox;
    @Mock EmailOutboxRepository emailOutboxRepository;
    @Mock EmailPayloadEncryptionService encryption;
    @Mock PasswordEncoder passwordEncoder;
    @Mock AuthRateLimitService rateLimitService;
    @Mock AccountDeletionRequestRepository deletionRequests;
    @Mock AddressRepository addresses;
    @Mock AppNotificationService appNotificationService;
    @Mock AppNotificationRepository appNotifications;
    @Mock NotificationPreferenceRepository notificationPreferences;
    @Mock AccountOtpChallengeRepository otpChallenges;
    @Mock SmsDeliveryService smsDelivery;
    @Mock WebAuthnCredentialRepository webAuthnCredentials;
    @Mock WebAuthnChallengeRepository webAuthnChallenges;

    @InjectMocks AccountManagementService service;
    private User user;

    @BeforeEach
    void setUp() {
        user = new User();
        user.setId(17L);
        user.setName("Original Name");
        user.setEmail("customer@example.com");
        user.setUsername("customer_17");
        user.setPhone("+8801700000000");
        user.setPhoneVerifiedAt(LocalDateTime.now().minusDays(1));
        user.setSmsOtpEnabled(true);
        user.setAccountStatus(AccountStatus.ACTIVE);
        org.mockito.Mockito.lenient().when(users.findByIdForUpdate(17L)).thenReturn(Optional.of(user));
    }

    @Test
    void updatesProfileAndNormalizesUsernameAndPhone() {
        service.updateProfile(17L, "  New Name  ", " +8801800000000 ", "New_User", "https://cdn.example.com/avatar.png");

        assertEquals("New Name", user.getName());
        assertEquals("+8801800000000", user.getPhone());
        assertEquals("new_user", user.getUsername());
        assertEquals("https://cdn.example.com/avatar.png", user.getAvatarUrl());
        assertNull(user.getPhoneVerifiedAt());
        assertFalse(user.isSmsOtpEnabled());
        verify(otpChallenges).findPendingForUpdate(17L, "SMS");
    }

    @Test
    void rejectsInvalidPhoneWithoutChangingProfile() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateProfile(17L, "New Name", "abc", "customer_17", null));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        assertEquals("Original Name", user.getName());
    }

    @Test
    void rejectsUsernameAlreadyOwnedByAnotherUser() {
        when(users.existsByUsernameIgnoreCase("taken_name")).thenReturn(true);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateProfile(17L, "New Name", user.getPhone(), "taken_name", null));
        assertEquals(HttpStatus.CONFLICT, ex.getStatusCode());
    }

    @Test
    void rejectsNonHttpsAvatarUrl() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateProfile(17L, "New Name", user.getPhone(), "customer_17", "http://example.com/a.png"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void rejectsAvatarUrlContainingUserInfo() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateProfile(17L, "New Name", user.getPhone(), "customer_17", "https://user:pass@example.com/a.png"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void updatesThemeCaseInsensitively() {
        service.updateTheme(17L, "dark");
        assertEquals("DARK", user.getThemePreference());
    }

    @Test
    void rejectsUnsupportedTheme() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateTheme(17L, "BLUE"));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
    }

    @Test
    void rejectsRevokingCurrentSession() {
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.revokeSession(17L, 91L, 91L));
        assertEquals(HttpStatus.BAD_REQUEST, ex.getStatusCode());
        verify(sessions, never()).findByIdAndUserId(anyLong(), anyLong());
    }

    @Test
    void rejectsRevokingSessionOwnedByDifferentUserOrMissing() {
        when(sessions.findByIdAndUserId(91L, 17L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.revokeSession(17L, 91L, 92L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void revokesAnotherActiveSession() {
        UserSession session = new UserSession();
        session.setId(91L);
        when(sessions.findByIdAndUserId(91L, 17L)).thenReturn(Optional.of(session));

        service.revokeSession(17L, 91L, 92L);

        assertNotNull(session.getRevokedAt());
        verify(sessions).save(session);
    }

    @Test
    void doesNotSaveAlreadyRevokedSessionAgain() {
        UserSession session = new UserSession();
        session.setId(91L);
        session.setRevokedAt(LocalDateTime.now().minusMinutes(1));
        when(sessions.findByIdAndUserId(91L, 17L)).thenReturn(Optional.of(session));

        service.revokeSession(17L, 91L, 92L);

        verify(sessions, never()).save(any(UserSession.class));
    }

    @Test
    void delegatesRevokingOtherSessionsAndReturnsCount() {
        when(sessions.revokeOtherSessions(eq(17L), eq(92L), any(LocalDateTime.class))).thenReturn(3);
        assertEquals(3, service.revokeOtherSessions(17L, 92L));
    }

    @Test
    void returnsLinkedProvidersSorted() {
        UserAuthProvider github = new UserAuthProvider(); github.setProvider("GITHUB");
        UserAuthProvider google = new UserAuthProvider(); google.setProvider("GOOGLE");
        when(providers.findAllByUser_Id(17L)).thenReturn(List.of(google, github));

        assertEquals(List.of("GITHUB", "GOOGLE"), service.linkedProviders(17L));
    }

    @Test
    void returnsNotFoundWhenAccountDoesNotExist() {
        when(users.findByIdForUpdate(404L)).thenReturn(Optional.empty());
        ResponseStatusException ex = assertThrows(ResponseStatusException.class,
                () -> service.updateTheme(404L, "DARK"));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }
}
