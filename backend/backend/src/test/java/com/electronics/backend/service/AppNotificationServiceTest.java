package com.electronics.backend.service;

import com.electronics.backend.entity.AppNotification;
import com.electronics.backend.entity.NotificationPreference;
import com.electronics.backend.entity.User;
import com.electronics.backend.enums.AccountStatus;
import com.electronics.backend.repository.AppNotificationRepository;
import com.electronics.backend.repository.NotificationPreferenceRepository;
import com.electronics.backend.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class AppNotificationServiceTest {
    @Mock AppNotificationRepository notifications;
    @Mock UserRepository users;
    @Mock NotificationPreferenceRepository preferences;
    @Mock EmailOutboxService emailOutbox;
    @Mock NotificationRealtimePublisher realtimePublisher;
    @InjectMocks AppNotificationService service;

    private User recipient;

    @BeforeEach
    void setUp() {
        recipient = new User();
        recipient.setId(20L);
        recipient.setEmail("recipient@example.com");
        recipient.setAccountStatus(AccountStatus.ACTIVE);
        org.mockito.Mockito.lenient().when(users.findByIdWithRoles(20L)).thenReturn(Optional.of(recipient));
        org.mockito.Mockito.lenient().when(preferences.findById(20L)).thenReturn(Optional.empty());
    }

    @Test
    void createsVisibleInAppNotificationAndSanitizesUnsafeTargetUrl() {
        when(notifications.save(any(AppNotification.class))).thenAnswer(invocation -> invocation.getArgument(0));

        service.createInAppOnly(20L, 10L, "ORDER_STATUS_CHANGED", "Order updated", "Your order changed", "https://evil.example", null);

        var captor = org.mockito.ArgumentCaptor.forClass(AppNotification.class);
        verify(notifications).save(captor.capture());
        AppNotification saved = captor.getValue();
        assertSame(recipient, saved.getRecipient());
        assertEquals("ORDER_STATUS_CHANGED", saved.getType());
        assertNull(saved.getTargetUrl());
        assertTrue(saved.isVisibleInApp());
        verifyNoInteractions(emailOutbox);
    }

    @Test
    void acceptsOnlySafeRelativeTargetUrl() {
        when(notifications.save(any(AppNotification.class))).thenAnswer(invocation -> invocation.getArgument(0));
        service.createInAppOnly(20L, null, "SYSTEM_ALERT", "Alert", "Message", "/account/security", null);
        var captor = org.mockito.ArgumentCaptor.forClass(AppNotification.class);
        verify(notifications).save(captor.capture());
        assertEquals("/account/security", captor.getValue().getTargetUrl());
    }

    @Test
    void ignoresNotificationWhenRecipientAndActorAreSame() {
        service.createInAppOnly(20L, 20L, "SYSTEM_ALERT", "Alert", "Message", "/account", null);
        verifyNoInteractions(notifications);
        verify(users, never()).findByIdWithRoles(anyLong());
    }

    @Test
    void ignoresNullRecipient() {
        service.createInAppOnly(null, 10L, "SYSTEM_ALERT", "Alert", "Message", "/account", null);
        verifyNoInteractions(notifications);
    }

    @Test
    void ignoresDuplicateDedupeKey() {
        when(notifications.existsByDedupeKey("event:1")).thenReturn(true);
        service.createInAppOnly(20L, 10L, "SYSTEM_ALERT", "Alert", "Message", "/account", "event:1");
        verify(notifications).existsByDedupeKey("event:1");
        verify(notifications, never()).save(any());
        verify(users, never()).findByIdWithRoles(anyLong());
    }

    @Test
    void ignoresMissingOrInactiveRecipient() {
        when(users.findByIdWithRoles(20L)).thenReturn(Optional.empty());
        service.createInAppOnly(20L, 10L, "SYSTEM_ALERT", "Alert", "Message", "/account", null);
        verify(notifications, never()).save(any());

        User disabled = new User(); disabled.setId(20L); disabled.setAccountStatus(AccountStatus.DISABLED);
        when(users.findByIdWithRoles(20L)).thenReturn(Optional.of(disabled));
        service.createInAppOnly(20L, 10L, "SYSTEM_ALERT", "Alert", "Message", "/account", null);
        verify(notifications, never()).save(any());
    }

    @Test
    void respectsInAppAndCategoryPreferences() {
        NotificationPreference preference = new NotificationPreference();
        preference.setUserId(20L);
        preference.setInAppEnabled(false);
        when(preferences.findById(20L)).thenReturn(Optional.of(preference));

        service.createInAppOnly(20L, 10L, "ORDER_STATUS_CHANGED", "Order", "Changed", "/account/orders", null);

        verify(notifications, never()).save(any());
    }

    @Test
    void listsUnreadNotificationsWithClampedPageAndSize() {
        Page<AppNotification> expected = new PageImpl<>(List.of(new AppNotification()));
        when(notifications.findAllByRecipient_IdAndVisibleInAppTrueAndReadAtIsNullOrderByCreatedAtDescIdDesc(eq(20L), any())).thenReturn(expected);

        Page<AppNotification> actual = service.list(20L, true, -5, 500);

        assertSame(expected, actual);
        verify(notifications).findAllByRecipient_IdAndVisibleInAppTrueAndReadAtIsNullOrderByCreatedAtDescIdDesc(20L, PageRequest.of(0, 50));
    }

    @Test
    void countsUnreadNotifications() {
        when(notifications.countByRecipient_IdAndVisibleInAppTrueAndReadAtIsNull(20L)).thenReturn(4L);
        assertEquals(4L, service.unreadCount(20L));
    }

    @Test
    void marksNotificationReadOnlyWhenItBelongsToUserAndIsVisible() {
        when(notifications.existsByIdAndRecipient_IdAndVisibleInAppTrue(7L, 20L)).thenReturn(true);
        service.markRead(20L, 7L);
        verify(notifications).markRead(eq(7L), eq(20L), any());
    }

    @Test
    void rejectsMarkingAnotherUsersNotificationRead() {
        when(notifications.existsByIdAndRecipient_IdAndVisibleInAppTrue(7L, 20L)).thenReturn(false);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.markRead(20L, 7L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
        verify(notifications, never()).markRead(anyLong(), anyLong(), any());
    }

    @Test
    void marksNotificationUnreadOnlyWhenItBelongsToUserAndIsVisible() {
        when(notifications.existsByIdAndRecipient_IdAndVisibleInAppTrue(7L, 20L)).thenReturn(true);
        service.markUnread(20L, 7L);
        verify(notifications).markUnread(7L, 20L);
    }

    @Test
    void marksAllNotificationsRead() {
        service.markAllRead(20L);
        verify(notifications).markAllRead(eq(20L), any());
    }

    @Test
    void rejectsDeletingNotificationNotOwnedByUser() {
        when(notifications.deleteVisibleByIdAndRecipient(7L, 20L)).thenReturn(0);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.remove(20L, 7L));
        assertEquals(HttpStatus.NOT_FOUND, ex.getStatusCode());
    }

    @Test
    void deletesVisibleNotificationOwnedByUser() {
        when(notifications.deleteVisibleByIdAndRecipient(7L, 20L)).thenReturn(1);
        assertDoesNotThrow(() -> service.remove(20L, 7L));
        verify(notifications).deleteVisibleByIdAndRecipient(7L, 20L);
    }

    @Test
    void createsDefaultPreferencesWhenNoneExist() {
        NotificationPreference result = service.getPreferences(20L);
        assertEquals(20L, result.getUserId());
        assertTrue(result.isInAppEnabled());
        assertTrue(result.isEmailEnabled());
        assertFalse(result.isPromotions());
    }

    @Test
    void savesAllNotificationPreferenceFlags() {
        NotificationPreference update = new NotificationPreference();
        update.setInAppEnabled(false); update.setEmailEnabled(false);
        update.setOrderUpdates(false); update.setPaymentUpdates(false); update.setShippingUpdates(false);
        update.setDiscussionUpdates(false); update.setPromotions(true); update.setProductPublications(false); update.setSystemAlerts(false);
        when(preferences.save(any(NotificationPreference.class))).thenAnswer(invocation -> invocation.getArgument(0));

        NotificationPreference saved = service.savePreferences(20L, update);

        assertFalse(saved.isInAppEnabled()); assertFalse(saved.isEmailEnabled());
        assertFalse(saved.isOrderUpdates()); assertFalse(saved.isPaymentUpdates());
        assertFalse(saved.isShippingUpdates()); assertFalse(saved.isDiscussionUpdates());
        assertTrue(saved.isPromotions()); assertFalse(saved.isProductPublications()); assertFalse(saved.isSystemAlerts());
        verify(preferences).save(any(NotificationPreference.class));
    }

    @Test
    void checksEmailPreferenceByNotificationCategory() {
        NotificationPreference preference = new NotificationPreference();
        preference.setPromotions(false);
        when(preferences.findById(20L)).thenReturn(Optional.of(preference));
        assertFalse(service.emailAllowed(20L, "PROMOTION"));
        assertTrue(service.emailAllowed(20L, "ORDER_STATUS_CHANGED"));
    }
}
